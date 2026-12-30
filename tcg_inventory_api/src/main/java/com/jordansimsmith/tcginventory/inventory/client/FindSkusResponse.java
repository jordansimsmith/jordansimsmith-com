package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record FindSkusResponse(
    @JsonProperty("skus") List<Sku> skus,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
