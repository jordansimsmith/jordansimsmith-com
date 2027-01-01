package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record GetUnitRequest(
    @JsonProperty("sku_id") String skuId, @JsonProperty("sequence_number") int sequenceNumber) {}
