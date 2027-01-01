package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CreateListingImageRequest(
    @JsonProperty("image_bytes") byte[] imageBytes, @JsonProperty("filename") String filename) {}
