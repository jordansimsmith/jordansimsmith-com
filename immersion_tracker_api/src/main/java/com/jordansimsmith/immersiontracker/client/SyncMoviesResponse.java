package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record SyncMoviesResponse(@JsonProperty("movies_added") int moviesAdded) {}
