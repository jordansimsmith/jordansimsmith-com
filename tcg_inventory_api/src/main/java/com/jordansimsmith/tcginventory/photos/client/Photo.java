package com.jordansimsmith.tcginventory.photos.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record Photo(@JsonProperty("photo_id") String photoId, @JsonProperty("url") String url) {}
