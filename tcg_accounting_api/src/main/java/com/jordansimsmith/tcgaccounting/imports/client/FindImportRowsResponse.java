package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record FindImportRowsResponse(
    @JsonProperty("rows") List<ImportRow> rows,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
