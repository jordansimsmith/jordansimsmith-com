package com.jordansimsmith.tcginventory.orders.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record FulfillOrderRequest(
    @JsonProperty("order_id") String orderId,
    @JsonProperty("tracking_number") @Nullable String trackingNumber) {}
