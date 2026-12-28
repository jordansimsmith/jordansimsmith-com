package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ImportSummary(
    @JsonProperty("import_id") String importId,
    @JsonProperty("filename") String filename,
    @JsonProperty("status") ImportStatus status,
    @JsonProperty("created_at") long createdAt,
    @JsonProperty("updated_at") long updatedAt) {}
