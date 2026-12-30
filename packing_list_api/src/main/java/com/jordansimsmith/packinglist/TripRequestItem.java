package com.jordansimsmith.packinglist;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record TripRequestItem(
    @JsonProperty("name") @Nullable String name,
    @JsonProperty("category") @Nullable String category,
    @JsonProperty("quantity") int quantity,
    @JsonProperty("tags") @Nullable List<String> tags,
    @JsonProperty("status") @Nullable String status) {}
