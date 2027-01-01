package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record FindCatalogCardsResponse(
    @JsonProperty("cards") List<CatalogCard> cards,
    @JsonProperty("page_number") int pageNumber,
    @JsonProperty("page_size") int pageSize,
    @JsonProperty("total_pages") int totalPages,
    @JsonProperty("total_cards") int totalCards,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
