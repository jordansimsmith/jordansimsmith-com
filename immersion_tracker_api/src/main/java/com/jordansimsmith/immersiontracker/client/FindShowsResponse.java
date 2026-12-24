package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record FindShowsResponse(@JsonProperty("shows") List<Show> shows) {}
