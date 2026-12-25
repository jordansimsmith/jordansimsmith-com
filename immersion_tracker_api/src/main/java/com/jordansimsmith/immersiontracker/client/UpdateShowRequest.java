package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateShowRequest(
    @JsonProperty("folder_name") String folderName, @JsonProperty("tvdb_id") int tvdbId) {}
