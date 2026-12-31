package com.jordansimsmith.tcginventory.catalog.server;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record CatalogSnapshot(
    @JsonProperty("schema_version") int schemaVersion,
    @JsonProperty("game") String game,
    @JsonProperty("external_source") String externalSource,
    @JsonProperty("catalog_source") String catalogSource,
    @JsonProperty("snapshot_id") String snapshotId,
    @JsonProperty("capture_started_at") long captureStartedAt,
    @JsonProperty("created_at") long createdAt,
    @JsonProperty("source_metadata") SourceMetadata sourceMetadata,
    @JsonProperty("capture_progress") @Nullable CaptureProgress captureProgress,
    @JsonProperty("sets") List<CardSet> sets,
    @JsonProperty("products") List<Product> products) {
  public record CaptureProgress(
      @JsonProperty("next_continuation") @Nullable String nextContinuation,
      @JsonProperty("total_products") int totalProducts) {}

  public record SourceMetadata(
      @JsonProperty("game_id") String gameId,
      @JsonProperty("endpoint") String endpoint,
      @JsonProperty("page_size") int pageSize,
      @JsonProperty("page_count") int pageCount,
      @JsonProperty("product_count") int productCount,
      @JsonProperty("set_count") int setCount) {}

  public record CardSet(
      @JsonProperty("set_id") String setId,
      @JsonProperty("set_code") @Nullable String setCode,
      @JsonProperty("set_name") String setName) {}

  public record Product(
      @JsonProperty("external_id") String externalId,
      @JsonProperty("name") String name,
      @JsonProperty("language") String language,
      @JsonProperty("set_id") String setId,
      @JsonProperty("collector_number") String collectorNumber,
      @JsonProperty("available_finishes") List<String> availableFinishes,
      @JsonProperty("fetchtcg_cards") Map<String, FetchTcgCard> fetchTcgCards,
      @JsonProperty("external_references") Map<String, String> externalReferences,
      @JsonProperty("alternative_group_ids") List<String> alternativeGroupIds,
      @JsonProperty("images") Images images) {}

  public record FetchTcgCard(
      @JsonProperty("card_id") String cardId, @JsonProperty("set_id") String setId) {}

  public record Images(
      @JsonProperty("front") @Nullable Image front, @JsonProperty("back") @Nullable Image back) {}

  public record Image(
      @JsonProperty("small") @Nullable String small,
      @JsonProperty("large") @Nullable String large) {}
}
