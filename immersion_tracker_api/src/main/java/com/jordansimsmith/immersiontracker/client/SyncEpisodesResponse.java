package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SyncEpisodesResponse(@JsonProperty("episodes_added") int episodesAdded) {}
