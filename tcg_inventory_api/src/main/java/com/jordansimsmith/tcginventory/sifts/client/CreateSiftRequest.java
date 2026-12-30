package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public record CreateSiftRequest(
    @JsonProperty("operation_id") String operationId,
    @JsonProperty("game") String game,
    @JsonProperty("csv") String csv,
    @JsonProperty("filename") @Nullable String filename,
    @JsonProperty("price_threshold") BigDecimal priceThreshold) {}
