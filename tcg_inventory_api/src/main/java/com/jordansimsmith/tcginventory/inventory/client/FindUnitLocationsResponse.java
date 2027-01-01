package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindUnitLocationsResponse(@JsonProperty("locations") List<UnitLocation> locations) {}
