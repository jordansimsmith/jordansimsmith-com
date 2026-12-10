package com.jordansimsmith.tcginventory.catalog.server;

import com.fasterxml.jackson.annotation.JsonProperty;
import javax.annotation.Nullable;

public record CatalogRefreshMessage(
    @JsonProperty("game") String game,
    @JsonProperty("scheduled_at") String scheduledAt,
    @JsonProperty("schema_version") @Nullable Integer schemaVersion) {}
