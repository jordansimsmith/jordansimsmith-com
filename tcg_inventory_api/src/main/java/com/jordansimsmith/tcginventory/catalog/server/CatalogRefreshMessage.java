package com.jordansimsmith.tcginventory.catalog.server;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CatalogRefreshMessage(
    @JsonProperty("game") String game,
    @JsonProperty("scheduled_at") String scheduledAt,
    @JsonProperty("schema_version") int schemaVersion) {}
