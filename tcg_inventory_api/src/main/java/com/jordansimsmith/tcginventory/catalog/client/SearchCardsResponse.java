package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record SearchCardsResponse(
    @JsonProperty("cards") List<Card> cards,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
