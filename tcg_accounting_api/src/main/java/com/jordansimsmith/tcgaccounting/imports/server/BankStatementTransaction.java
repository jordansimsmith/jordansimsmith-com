package com.jordansimsmith.tcgaccounting.imports.server;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record BankStatementTransaction(
    int sourceRowNumber,
    LocalDate date,
    String bankTransactionId,
    String transactionType,
    String chequeNumber,
    String payee,
    String memo,
    BigDecimal amount) {}
