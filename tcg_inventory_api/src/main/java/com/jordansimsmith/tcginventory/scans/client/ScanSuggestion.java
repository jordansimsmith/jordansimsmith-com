package com.jordansimsmith.tcginventory.scans.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jordansimsmith.tcginventory.catalog.client.Card;

public record ScanSuggestion(
    @JsonProperty("score") double score, @JsonProperty("card") Card card) {}
