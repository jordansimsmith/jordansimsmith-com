package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record UpdateSkuRequest(
    @JsonProperty("sku_id") String skuId,
    @JsonProperty("price") @Nullable BigDecimal price,
    @JsonProperty("dirty") @Nullable Boolean dirty,
    @JsonProperty("version") @Nullable Integer version) {}
