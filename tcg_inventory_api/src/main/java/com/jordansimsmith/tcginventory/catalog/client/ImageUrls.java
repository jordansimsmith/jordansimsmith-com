package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record ImageUrls(
    @JsonProperty("small") @Nullable String small,
    @JsonProperty("normal") @Nullable String normal) {}
