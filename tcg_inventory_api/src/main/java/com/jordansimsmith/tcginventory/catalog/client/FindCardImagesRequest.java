package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindCardImagesRequest(
    @JsonProperty("game") String game, @JsonProperty("external_ids") List<String> externalIds) {}
