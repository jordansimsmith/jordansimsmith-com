package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FetchTcgCard(
    @JsonProperty("card_id") String cardId, @JsonProperty("set_id") String setId) {}
