package com.jordansimsmith.tcginventory.orders.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record OrderLine(
    @JsonProperty("game") String game,
    @JsonProperty("name") String name,
    @JsonProperty("set_code") @Nullable String setCode,
    @JsonProperty("set_name") String setName,
    @JsonProperty("collector_number") String collectorNumber,
    @JsonProperty("finish") String finish,
    @JsonProperty("condition") String condition,
    @JsonProperty("quantity") int quantity,
    @JsonProperty("price") @Nullable String price,
    @JsonProperty("listed_price") @Nullable String listedPrice) {}
