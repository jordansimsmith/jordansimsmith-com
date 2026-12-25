package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Movie(
    @JsonProperty("file_name") String fileName, @JsonProperty("tmdb_id") Integer tmdbId) {}
