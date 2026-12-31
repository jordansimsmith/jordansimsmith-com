package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record GetImportResponse(
    @JsonProperty("import_id") String importId,
    @JsonProperty("filename") String filename,
    @JsonProperty("source_byte_count") int sourceByteCount,
    @JsonProperty("bank_account") @Nullable String bankAccount,
    @JsonProperty("status") ImportStatus status,
    @JsonProperty("source_row_count") @Nullable Integer sourceRowCount,
    @JsonProperty("duplicate_row_count") @Nullable Integer duplicateRowCount,
    @JsonProperty("excluded_row_count") @Nullable Integer excludedRowCount,
    @JsonProperty("new_row_count") @Nullable Integer newRowCount,
    @JsonProperty("written_row_count") int writtenRowCount,
    @JsonProperty("created_at") long createdAt,
    @JsonProperty("updated_at") long updatedAt) {}
