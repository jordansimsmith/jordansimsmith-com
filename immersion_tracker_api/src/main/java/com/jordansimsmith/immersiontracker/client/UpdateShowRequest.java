package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record UpdateShowRequest(
    @JsonProperty("folder_name") String folderName, @JsonProperty("tvdb_id") int tvdbId) {}
