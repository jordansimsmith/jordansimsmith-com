package com.jordansimsmith.packinglist;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record UpdateTripRequest(
    @JsonProperty("trip_id") @Nullable String tripId,
    @JsonProperty("name") @Nullable String name,
    @JsonProperty("destination") @Nullable String destination,
    @JsonProperty("departure_date") @Nullable String departureDate,
    @JsonProperty("return_date") @Nullable String returnDate,
    @JsonProperty("items") @Nullable List<TripRequestItem> items) {}
