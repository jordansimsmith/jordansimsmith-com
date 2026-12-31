package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindTransactionsRequest(
    @JsonProperty("bank_account") String bankAccount,
    @JsonProperty("bank_transaction_ids") List<String> bankTransactionIds) {}
