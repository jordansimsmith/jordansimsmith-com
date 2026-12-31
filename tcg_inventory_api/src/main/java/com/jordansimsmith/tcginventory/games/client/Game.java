package com.jordansimsmith.tcginventory.games.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Game(
    @JsonProperty("id") String id,
    @JsonProperty("display_name") String displayName,
    @JsonProperty("external_source") String externalSource,
    @JsonProperty("language") Language language,
    @JsonProperty("scanning_enabled") boolean scanningEnabled,
    @JsonProperty("csv_import_enabled") boolean csvImportEnabled,
    @JsonProperty("sifting_enabled") boolean siftingEnabled,
    @JsonProperty("default_sift_price_threshold") @Nullable String defaultSiftPriceThreshold,
    @JsonProperty("default_finish_id") String defaultFinishId,
    @JsonProperty("finishes") List<Finish> finishes,
    @JsonProperty("scan_review_image_regions") List<ScanReviewImageRegion> scanReviewImageRegions,
    @JsonProperty("scan_confirmation_name_keywords") List<String> scanConfirmationNameKeywords,
    @JsonProperty("scan_confirmation_set_keywords") List<String> scanConfirmationSetKeywords) {
  public Game {
    if (finishes.stream().noneMatch(finish -> finish.id().equals(defaultFinishId))) {
      throw new IllegalArgumentException(
          "unsupported default finish for " + id + ": " + defaultFinishId);
    }
  }
}
