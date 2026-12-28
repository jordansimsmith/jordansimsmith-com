package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import javax.annotation.Nullable;

public record FindImportsResponse(
    @JsonProperty("imports") List<ImportSummary> imports,
    @JsonProperty("active_import_id") @Nullable String activeImportId,
    @JsonProperty("next_continuation") @Nullable String nextContinuation) {}
