package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Unit(
    @JsonProperty("sequence_number") int sequenceNumber,
    @JsonProperty("location") String location,
    @JsonProperty("status") UnitStatus status,
    @JsonProperty("photos") List<String> photos,
    @JsonProperty("created_at") long createdAt,
    @JsonProperty("updated_at") @Nullable Long updatedAt,
    @JsonProperty("reservation_id") @Nullable String reservationId) {}
