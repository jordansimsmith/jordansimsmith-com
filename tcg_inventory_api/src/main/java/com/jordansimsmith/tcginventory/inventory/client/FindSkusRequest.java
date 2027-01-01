package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record FindSkusRequest(
    @JsonProperty("game") @Nullable String game,
    @JsonProperty("search") @Nullable String search,
    @JsonProperty("dirty") @Nullable Boolean dirty,
    @JsonProperty("limit") @Nullable Integer limit,
    @JsonProperty("continuation") @Nullable String continuation) {}
