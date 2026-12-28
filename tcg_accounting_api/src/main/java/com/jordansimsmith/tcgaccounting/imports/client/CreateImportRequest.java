package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateImportRequest(
    @JsonProperty("filename") String filename, @JsonProperty("csv") String csv) {}
