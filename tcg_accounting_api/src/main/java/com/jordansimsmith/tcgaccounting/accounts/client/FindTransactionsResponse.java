package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindTransactionsResponse(
    @JsonProperty("transactions") List<Transaction> transactions) {}
