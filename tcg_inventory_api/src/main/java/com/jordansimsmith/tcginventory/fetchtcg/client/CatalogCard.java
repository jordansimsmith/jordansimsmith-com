package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record CatalogCard(
    @JsonProperty("id") String id,
    @JsonProperty("name") String name,
    @JsonProperty("game_id") String gameId,
    @JsonProperty("set") CatalogSet set,
    @JsonProperty("collector_number") String collectorNumber,
    @JsonProperty("finish_id") String finishId,
    @JsonProperty("print_version") @Nullable PrintVersion printVersion,
    @JsonProperty("front_image_small_url") @Nullable String frontImageSmallUrl,
    @JsonProperty("front_image_large_url") @Nullable String frontImageLargeUrl,
    @JsonProperty("back_image_small_url") @Nullable String backImageSmallUrl,
    @JsonProperty("back_image_large_url") @Nullable String backImageLargeUrl,
    @JsonProperty("external_references") Map<String, String> externalReferences,
    @JsonProperty("card_group_id") @Nullable Integer cardGroupId) {
  public record CatalogSet(
      @JsonProperty("id") String id,
      @JsonProperty("code") @Nullable String code,
      @JsonProperty("name") String name) {}

  public record PrintVersion(
      @JsonProperty("code") String code, @JsonProperty("name") @Nullable String name) {}
}
