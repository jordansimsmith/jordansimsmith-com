package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record GetOfferResponse(
    @JsonProperty("offer_id") long offerId,
    @JsonProperty("tracking_eligible") @Nullable Boolean trackingEligible,
    @JsonProperty("tracking_sent") @Nullable Boolean trackingSent,
    @JsonProperty("tracking_number") @Nullable String trackingNumber,
    @JsonProperty("fulfillments") @Nullable List<Fulfillment> fulfillments,
    @JsonProperty("review_eligible") @Nullable Boolean reviewEligible,
    @JsonProperty("review_submitted") @Nullable Boolean reviewSubmitted) {
  public record Fulfillment(@JsonProperty("tracking_number") @Nullable String trackingNumber) {}
}
