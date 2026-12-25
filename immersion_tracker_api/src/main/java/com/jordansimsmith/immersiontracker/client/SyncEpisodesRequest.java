package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record SyncEpisodesRequest(@JsonProperty("episodes") List<Episode> episodes) {}
