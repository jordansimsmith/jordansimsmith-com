package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Episode(
    @JsonProperty("folder_name") String folderName, @JsonProperty("file_name") String fileName) {}
