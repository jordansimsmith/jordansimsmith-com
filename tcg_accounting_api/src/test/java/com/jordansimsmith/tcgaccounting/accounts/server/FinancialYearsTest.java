package com.jordansimsmith.tcgaccounting.accounts.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.time.FakeClock;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FinancialYearsTest {
  @Test
  public void currentShouldChangeAtAprilInAuckland() {
    // arrange
    var clock = new FakeClock();
    var years = new FinancialYears(clock);
    // act
    clock.setTime(Instant.parse("2027-03-31T10:59:59Z"));
    var before = years.getCurrentFinancialYear();
    clock.setTime(Instant.parse("2027-03-31T11:00:00Z"));
    var after = years.getCurrentFinancialYear();
    // assert
    assertThat(before).isEqualTo(2027);
    assertThat(after).isEqualTo(2028);
  }

  @Test
  public void getShouldStartFirstReportingPeriodAtCommencement() {
    // arrange
    var years = new FinancialYears(new FakeClock());
    // act
    var first = years.get(2027);
    var next = years.get(2028);
    // assert
    assertThat(first.startDate()).isEqualTo("2026-04-01");
    assertThat(first.endDate()).isEqualTo("2027-03-31");
    assertThat(first.reportingStartDate()).isEqualTo("2026-08-03");
    assertThat(first.status()).isEqualTo("empty");
    assertThat(next.startDate()).isEqualTo("2027-04-01");
    assertThat(next.endDate()).isEqualTo("2028-03-31");
    assertThat(next.reportingStartDate()).isEqualTo(next.startDate());
  }
}
