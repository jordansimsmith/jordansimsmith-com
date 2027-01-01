package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record UpdateOfferTrackingRequest(
    @JsonProperty("offer_id") long offerId,
    @JsonProperty("tracking_carrier") TrackingCarrier trackingCarrier,
    @JsonProperty("tracking_number") String trackingNumber) {}
