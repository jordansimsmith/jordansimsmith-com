package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record ImageUrls(
    @JsonProperty("small") @Nullable String small,
    @JsonProperty("normal") @Nullable String normal) {}
