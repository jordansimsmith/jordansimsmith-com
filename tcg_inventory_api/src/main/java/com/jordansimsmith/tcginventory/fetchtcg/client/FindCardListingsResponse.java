package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record FindCardListingsResponse(
    @JsonProperty("listings") List<CardListing> listings,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
