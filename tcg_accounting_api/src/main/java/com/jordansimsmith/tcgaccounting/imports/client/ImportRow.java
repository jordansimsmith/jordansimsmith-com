package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ImportRow(
    @JsonProperty("row_id") String rowId,
    @JsonProperty("source_row_number") int sourceRowNumber,
    @JsonProperty("bank_transaction_id") String bankTransactionId,
    @JsonProperty("date") String date,
    @JsonProperty("financial_year") int financialYear,
    @JsonProperty("transaction_type") String transactionType,
    @JsonProperty("cheque_number") String chequeNumber,
    @JsonProperty("payee") String payee,
    @JsonProperty("memo") String memo,
    @JsonProperty("amount") String amount,
    @JsonProperty("category") String category,
    @JsonProperty("version") int version) {}
