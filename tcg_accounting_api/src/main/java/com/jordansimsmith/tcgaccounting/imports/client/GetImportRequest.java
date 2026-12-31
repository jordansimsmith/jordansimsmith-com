package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record GetImportRequest(@JsonProperty("import_id") String importId) {}
