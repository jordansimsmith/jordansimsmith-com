package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record Episode(
    @JsonProperty("folder_name") String folderName, @JsonProperty("file_name") String fileName) {}
