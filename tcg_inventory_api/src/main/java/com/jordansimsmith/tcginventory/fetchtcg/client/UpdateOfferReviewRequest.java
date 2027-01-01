package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record UpdateOfferReviewRequest(
    @JsonProperty("offer_id") long offerId, @JsonProperty("rating") int rating) {}
