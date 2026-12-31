package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindFinancialYearsResponse(
    @JsonProperty("current_financial_year") int currentFinancialYear,
    @JsonProperty("financial_years") List<FinancialYear> financialYears) {}
