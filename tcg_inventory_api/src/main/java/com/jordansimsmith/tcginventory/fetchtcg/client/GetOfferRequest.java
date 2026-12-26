package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GetOfferRequest(@JsonProperty("offer_id") long offerId) {}
