package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SyncYoutubeResponse(@JsonProperty("videos_added") int videosAdded) {}
