package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record SyncSpotifyRequest(
    @JsonProperty("episode_ids") List<String> episodeIds,
    @Nullable @JsonProperty("backfill") Boolean backfill) {}
