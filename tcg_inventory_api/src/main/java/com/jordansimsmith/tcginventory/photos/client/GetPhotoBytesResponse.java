package com.jordansimsmith.tcginventory.photos.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record GetPhotoBytesResponse(@JsonProperty("photo_bytes") byte[] photoBytes) {}
