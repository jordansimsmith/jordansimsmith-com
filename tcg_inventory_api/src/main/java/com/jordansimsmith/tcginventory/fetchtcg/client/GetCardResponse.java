package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record GetCardResponse(
    @JsonProperty("id") String id,
    @JsonProperty("name") String name,
    @JsonProperty("market_price") @Nullable BigDecimal marketPrice,
    @JsonProperty("external_references") Map<String, String> externalReferences) {}
