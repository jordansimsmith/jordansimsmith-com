package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SyncSpotifyResponse(@JsonProperty("episodes_added") int episodesAdded) {}
