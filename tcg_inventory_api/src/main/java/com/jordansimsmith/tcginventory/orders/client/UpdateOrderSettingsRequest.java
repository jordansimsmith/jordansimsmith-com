package com.jordansimsmith.tcginventory.orders.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record UpdateOrderSettingsRequest(
    @JsonProperty("track_orders_after") @Nullable Long trackOrdersAfter) {}
