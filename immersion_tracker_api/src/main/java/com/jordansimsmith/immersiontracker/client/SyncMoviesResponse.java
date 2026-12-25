package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SyncMoviesResponse(@JsonProperty("movies_added") int moviesAdded) {}
