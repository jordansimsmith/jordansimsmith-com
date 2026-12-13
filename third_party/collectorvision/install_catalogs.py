"""Install pinned CollectorVision catalogs from Bazel inputs."""

import argparse
import json
import tempfile
from pathlib import Path

from collector_vision import CatalogV2Downloader


def install_catalogs(feed_path: Path, assets: dict[str, Path], output: Path) -> None:
    feed_bytes = feed_path.read_bytes()
    feed = json.loads(feed_bytes)
    catalogs = []
    for family, configuration in feed["families"].items():
        for key, catalog in configuration["catalogs"].items():
            catalogs.append((f"{family}/{key}", catalog["current_version"]))
            for asset in catalog["base"]["assets"].values():
                asset["url"] = assets[asset["url"]].resolve().as_uri()

    with tempfile.TemporaryDirectory() as temporary:
        local_feed = Path(temporary) / "feed.json"
        local_feed.write_text(json.dumps(feed), encoding="utf-8")
        for key, version in catalogs:
            CatalogV2Downloader.install_catalog(
                key,
                cache_dir=output,
                version=version,
                feed_url=local_feed.as_uri(),
            )

    # keep build-machine paths out of the runtime feed.
    (output / "catalog-v2" / "feed.json").write_bytes(feed_bytes)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--feed", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--asset", nargs=2, action="append", default=[])
    args = parser.parse_args()
    install_catalogs(
        args.feed,
        {url: Path(path) for url, path in args.asset},
        args.output,
    )


if __name__ == "__main__":
    main()
