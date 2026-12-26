package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateOfferReviewRequest(
    @JsonProperty("offer_id") long offerId, @JsonProperty("rating") int rating) {}
