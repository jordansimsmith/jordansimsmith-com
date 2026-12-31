package com.jordansimsmith.tcgaccounting.imports.server;

import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record ParsedBankStatement(
    String bankAccount, List<BankStatementTransaction> transactions) {}
