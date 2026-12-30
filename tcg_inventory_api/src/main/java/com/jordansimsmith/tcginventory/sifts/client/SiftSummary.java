package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record SiftSummary(
    @JsonProperty("sift_id") String siftId,
    @JsonProperty("game") String game,
    @JsonProperty("filename") @Nullable String filename,
    @JsonProperty("row_count") int rowCount,
    @JsonProperty("price_threshold") String priceThreshold,
    @JsonProperty("price_currency") String priceCurrency,
    @JsonProperty("created_at") long createdAt) {}
