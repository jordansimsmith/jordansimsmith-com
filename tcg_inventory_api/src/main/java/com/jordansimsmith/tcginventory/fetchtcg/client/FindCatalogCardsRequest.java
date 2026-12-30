package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record FindCatalogCardsRequest(
    @JsonProperty("game_id") String gameId,
    @JsonProperty("limit") int limit,
    @JsonProperty("continuation") @Nullable String continuation) {}
