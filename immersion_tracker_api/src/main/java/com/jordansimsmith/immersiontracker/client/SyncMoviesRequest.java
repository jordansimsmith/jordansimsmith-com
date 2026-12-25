package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record SyncMoviesRequest(@JsonProperty("movies") List<Movie> movies) {}
