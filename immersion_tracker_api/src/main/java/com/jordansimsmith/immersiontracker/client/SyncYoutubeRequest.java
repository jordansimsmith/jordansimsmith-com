package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record SyncYoutubeRequest(@JsonProperty("video_ids") List<String> videoIds) {}
