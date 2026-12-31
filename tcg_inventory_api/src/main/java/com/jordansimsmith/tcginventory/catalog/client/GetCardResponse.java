package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record GetCardResponse(
    @JsonProperty("card") Card card,
    @JsonProperty("fetchtcg_cards") Map<String, List<FetchTcgCard>> fetchTcgCards) {}
