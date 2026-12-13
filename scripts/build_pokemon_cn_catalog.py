"""Build an offline CollectorVision v1 catalog from a FetchTCG CN snapshot."""

import argparse
import gzip
import hashlib
import json
import os
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import quote, urlsplit
from urllib.request import Request, urlopen

import numpy as np
from collector_vision import NeuralEmbedder
from PIL import Image
from python.runfiles import runfiles

BATCH_SIZE = 8
EMBEDDING_WORKERS = 4


def download_image(url: str, cache: Path) -> Path:
    path = cache / hashlib.sha256(url.encode()).hexdigest()
    if path.exists():
        return path
    parsed = urlsplit(url)
    encoded_url = parsed._replace(path=quote(parsed.path, safe="/%:@")).geturl()
    for attempt in range(3):
        try:
            request = Request(
                encoded_url, headers={"User-Agent": "CollectorVision catalog builder"}
            )
            with urlopen(request, timeout=60) as response:
                image = response.read()
        except OSError:
            if attempt == 2:
                raise
            print(f"retrying image download: {url}", flush=True)
            time.sleep(attempt + 1)
        else:
            break
    path.with_suffix(".part").write_bytes(image)
    path.with_suffix(".part").replace(path)
    return path


def embed_batch(
    entries: list[tuple[str, dict]], image_cache: Path, embedder: NeuralEmbedder
) -> np.ndarray:
    images = []
    try:
        for card_id, card in entries:
            path = image_cache / hashlib.sha256(card["image_url"].encode()).hexdigest()
            try:
                with Image.open(path) as image:
                    images.append(image.convert("RGB"))
            except OSError as error:
                raise ValueError(
                    f"cannot decode reference image for {card_id}"
                ) from error
        return embedder.embed(images).astype(np.float32)
    finally:
        for image in images:
            image.close()


def build_catalog(args: argparse.Namespace) -> None:
    snapshot_bytes = args.snapshot.read_bytes()
    if snapshot_bytes.startswith(b"\x1f\x8b"):
        snapshot_bytes = gzip.decompress(snapshot_bytes)
    snapshot = json.loads(snapshot_bytes)
    if (
        snapshot["schema_version"] != 2
        or snapshot["game"] != "pokemon_cn"
        or snapshot["external_source"] != "fetchtcg"
        or snapshot["catalog_source"] != "fetchtcg"
    ):
        raise ValueError("expected a schema-v2 FetchTCG pokemon_cn snapshot")
    progress = snapshot.get("capture_progress")
    if progress is not None and progress["next_continuation"] is not None:
        raise ValueError("snapshot capture is incomplete")

    products = sorted(snapshot["products"], key=lambda product: product["external_id"])
    ids = [product["external_id"] for product in products]
    if len(ids) != len(set(ids)):
        raise ValueError("snapshot contains duplicate product IDs")

    cards = {}
    excluded_ids = []
    for product in products:
        front = product["images"]["front"]
        if front is None or front.get("large") is None:
            excluded_ids.append(product["external_id"])
            continue
        cards[product["external_id"]] = {
            "name": product["name"],
            "finishes": product["available_finishes"],
            "set_id": product["set_id"],
            "collector_number": product["collector_number"],
            "image_url": front["large"],
        }
    if not cards:
        raise ValueError("snapshot has no products with large front images")
    print(f"products: {len(products)}, eligible: {len(cards)}", flush=True)
    print(f"excluded IDs ({len(excluded_ids)}): {json.dumps(excluded_ids)}", flush=True)

    model = Path(runfiles.Create().Rlocation(args.model))
    if hashlib.sha256(model.read_bytes()).hexdigest() != args.model_sha256:
        raise ValueError("Milo model does not match the pinned checksum")
    embedder = NeuralEmbedder(
        checkpoint=model, provider="cpu", batch_size=BATCH_SIZE, num_threads=2
    )

    args.image_cache.mkdir(parents=True, exist_ok=True)
    urls = list(dict.fromkeys(card["image_url"] for card in cards.values()))
    with ThreadPoolExecutor(max_workers=8) as executor:
        paths = executor.map(download_image, urls, [args.image_cache] * len(urls))
        for index, _ in enumerate(paths, start=1):
            if index % 500 == 0 or index == len(urls):
                print(f"downloaded/cached: {index}/{len(urls)}", flush=True)

    embeddings = []
    entries = list(cards.items())
    with ThreadPoolExecutor(max_workers=EMBEDDING_WORKERS) as executor:
        for offset in range(0, len(entries), BATCH_SIZE * EMBEDDING_WORKERS):
            completed = min(offset + BATCH_SIZE * EMBEDDING_WORKERS, len(entries))
            batches = [
                executor.submit(
                    embed_batch,
                    entries[start : start + BATCH_SIZE],
                    args.image_cache,
                    embedder,
                )
                for start in range(offset, completed, BATCH_SIZE)
            ]
            embeddings.extend(batch.result() for batch in batches)
            if completed % (BATCH_SIZE * 64) == 0 or completed == len(entries):
                print(f"embedded: {completed}/{len(entries)}", flush=True)

    metadata = {
        "catalog_version": snapshot["created_at"],
        "snapshot_id": snapshot["snapshot_id"],
        "snapshot_sha256": hashlib.sha256(snapshot_bytes).hexdigest(),
        "collectorvision_commit": args.collectorvision_commit,
        "model_sha256": args.model_sha256,
        "excluded_ids": excluded_ids,
        "sets": snapshot["sets"],
        "cards": cards,
    }
    specification = {
        "kind": "neural",
        "algo_key": "milo1",
        "image_size": 448,
        "game": "pokemon_cn",
        "source": "fetchtcg",
        "primary_key_name": "fetchtcg_card_id",
    }
    args.output_dir.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.output_dir) as temporary:
        temporary = Path(temporary)
        np.savez_compressed(
            temporary / "catalog.npz",
            embeddings=np.concatenate(embeddings),
            card_ids=np.asarray(list(cards), dtype=str),
            source=np.array("fetchtcg"),
            embedder_spec=np.array(json.dumps(specification, sort_keys=True)),
        )
        (temporary / "metadata.json").write_text(
            json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
        )
        for filename in ("catalog.npz", "metadata.json"):
            (temporary / filename).replace(args.output_dir / filename)
    print(f"catalog written to {args.output_dir}", flush=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--snapshot", type=Path, required=True)
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=Path("third_party/collectorvision/pokemon_cn"),
    )
    parser.add_argument(
        "--image-cache", type=Path, default=Path("tmp/pokemon-cn-catalog-images")
    )
    parser.add_argument("--model", required=True)
    parser.add_argument("--model-sha256", required=True)
    parser.add_argument("--collectorvision-commit", required=True)
    args = parser.parse_args()
    workspace = Path(os.environ["BUILD_WORKSPACE_DIRECTORY"])
    args.snapshot = workspace / args.snapshot
    args.output_dir = workspace / args.output_dir
    args.image_cache = workspace / args.image_cache
    build_catalog(args)


if __name__ == "__main__":
    main()
