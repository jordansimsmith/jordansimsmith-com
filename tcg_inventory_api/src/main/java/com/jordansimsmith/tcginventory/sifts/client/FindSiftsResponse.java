package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record FindSiftsResponse(
    @JsonProperty("sifts") List<SiftSummary> sifts,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
