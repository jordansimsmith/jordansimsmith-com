package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Show(
    @JsonProperty("folder_name") String folderName,
    @Nullable @JsonProperty("tvdb_id") Integer tvdbId,
    @Nullable @JsonProperty("tvdb_name") String tvdbName,
    @Nullable @JsonProperty("tvdb_image") String tvdbImage) {}
