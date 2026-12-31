package com.jordansimsmith.tcgaccounting.accounts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FinancialYear(
    @JsonProperty("financial_year") int financialYear,
    @JsonProperty("start_date") String startDate,
    @JsonProperty("end_date") String endDate,
    @JsonProperty("reporting_start_date") String reportingStartDate,
    @JsonProperty("status") String status) {}
