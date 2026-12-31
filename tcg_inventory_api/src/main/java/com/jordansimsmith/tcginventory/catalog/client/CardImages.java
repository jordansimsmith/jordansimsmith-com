package com.jordansimsmith.tcginventory.catalog.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CardImages(
    @JsonProperty("external_id") String externalId,
    @JsonProperty("image_urls") ImageUrls imageUrls) {}
