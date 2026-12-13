"""Scan identification for Simplified Chinese Pokémon."""

import json
import os
from pathlib import Path
from typing import Self

import numpy as np
from collector_vision import CatalogV1, NeuralCornerDetector

from .pokemon_scan_identifier import PokemonScanIdentifier
from .scan_identifier import CACHE_ENV, SEARCH_TOP_K


class PokemonChineseScanIdentifier(PokemonScanIdentifier):
    game = "pokemon_cn"

    def __init__(
        self, catalog: CatalogV1, detector: NeuralCornerDetector, metadata: dict
    ):
        super().__init__(catalog, detector)
        self._metadata = metadata
        cards = metadata["cards"]
        if set(catalog.card_ids) != set(cards):
            raise ValueError("CN catalog IDs do not match companion metadata")
        self._catalogs_by_finish = {}
        for finish in ("normal", "holofoil"):
            indices = [
                index
                for index, card_id in enumerate(catalog.card_ids)
                if finish in cards[card_id]["finishes"]
            ]
            self._catalogs_by_finish[finish] = CatalogV1(
                embeddings=catalog.embeddings[indices],
                card_ids=[catalog.card_ids[index] for index in indices],
                source=catalog.source,
                embedder_spec=catalog.embedder_spec,
            )

    @classmethod
    def load(cls) -> Self:
        detector = cls._load_detector()
        directory = Path(os.environ[CACHE_ENV]) / "pokemon_cn"
        catalog = CatalogV1.load(directory / "catalog.npz")
        metadata = json.loads((directory / "metadata.json").read_text(encoding="utf-8"))
        _ = catalog.embedder
        return cls(catalog, detector, metadata)

    @property
    def catalog_version(self) -> int:
        return self._metadata["catalog_version"]

    def _search_records(self, embedding: np.ndarray, finish: str) -> list[dict]:
        catalog = self._catalogs_by_finish[finish]
        return [
            {
                "id": card_id,
                "name": self._metadata["cards"][card_id]["name"],
                "score": score,
            }
            for score, card_id in catalog.search(embedding, top_k=SEARCH_TOP_K)
        ]
