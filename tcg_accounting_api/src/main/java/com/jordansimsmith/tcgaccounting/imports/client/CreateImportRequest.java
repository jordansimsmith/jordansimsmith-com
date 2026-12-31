package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CreateImportRequest(
    @JsonProperty("filename") String filename, @JsonProperty("csv") String csv) {}
