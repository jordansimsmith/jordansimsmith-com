package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GetFinancialYearRequest(@JsonProperty("financial_year") String financialYear) {}
