package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateImportResponse(@JsonProperty("import_id") String importId) {}
