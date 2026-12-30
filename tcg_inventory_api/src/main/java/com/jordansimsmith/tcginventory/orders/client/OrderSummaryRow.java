package com.jordansimsmith.tcginventory.orders.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record OrderSummaryRow(
    @JsonProperty("sku_id") String skuId, @JsonProperty("price") @Nullable String price) {}
