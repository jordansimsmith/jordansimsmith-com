package com.jordansimsmith.tcgaccounting.imports.server;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankStatementTransaction(
    int sourceRowNumber,
    LocalDate date,
    String bankTransactionId,
    String transactionType,
    String chequeNumber,
    String payee,
    String memo,
    BigDecimal amount) {}
