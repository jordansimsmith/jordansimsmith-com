package com.jordansimsmith.tcgaccounting.imports.server;

import java.util.List;

public record ParsedBankStatement(
    String bankAccount, List<BankStatementTransaction> transactions) {}
