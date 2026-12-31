package com.jordansimsmith.tcgaccounting.accounts.server;

import com.jordansimsmith.tcgaccounting.accounts.client.FinancialYear;
import com.jordansimsmith.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FinancialYears {
  private static final LocalDate COMMENCEMENT = LocalDate.of(2026, 8, 3);
  private final Clock clock;

  public FinancialYears(Clock clock) {
    this.clock = clock;
  }

  public int getCurrentFinancialYear() {
    var today = clock.now().atZone(ZoneId.of("Pacific/Auckland")).toLocalDate();
    return today.getMonthValue() >= 4 ? today.getYear() + 1 : today.getYear();
  }

  public FinancialYear get(int year) {
    var start = LocalDate.of(year - 1, 4, 1);
    var end = LocalDate.of(year, 3, 31);
    var reportingStart = year == 2027 ? COMMENCEMENT : start;
    return new FinancialYear(
        year, start.toString(), end.toString(), reportingStart.toString(), "empty");
  }
}
