package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ReserveUnitResponse(@JsonProperty("sequence_number") int sequenceNumber) {}
