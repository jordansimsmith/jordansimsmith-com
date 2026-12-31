"""Scan identification for Riftbound."""

from collections.abc import Iterator

from .scan_identifier import ScanIdentifier
from .scan_repository import ScanSuggestion


class RiftboundScanIdentifier(ScanIdentifier):
    game = "riftbound"
    _catalog_game = "riftbound"
    _source = "tcgplayer"
    _pinned_version = 30

    def _filter_suggestions(
        self, records: list[dict], finish: str
    ) -> Iterator[ScanSuggestion]:
        for record in records:
            yield ScanSuggestion(record["id"], record["name"], float(record["score"]))
