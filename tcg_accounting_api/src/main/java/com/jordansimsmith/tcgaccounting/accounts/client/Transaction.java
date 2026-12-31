package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record Transaction(
    @JsonProperty("bank_account") String bankAccount,
    @JsonProperty("bank_transaction_id") String bankTransactionId,
    @JsonProperty("date") String date,
    @JsonProperty("transaction_type") String transactionType,
    @JsonProperty("cheque_number") String chequeNumber,
    @JsonProperty("payee") String payee,
    @JsonProperty("memo") String memo,
    @JsonProperty("amount") String amount) {}
