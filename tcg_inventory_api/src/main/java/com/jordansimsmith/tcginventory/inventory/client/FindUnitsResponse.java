package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record FindUnitsResponse(
    @JsonProperty("units") List<Unit> units,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
