package com.jordansimsmith.tcginventory.pricing.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class PricingPolicyTest {
  private PricingPolicy policy;

  @BeforeEach
  void setUp() {
    policy = new PricingPolicy();
  }

  @ParameterizedTest
  @CsvSource({
    "0.00, 0.25",
    "0.10, 0.25",
    "0.25, 0.35",
    "0.74, 0.95",
    "1.00, 1.30",
    "1.99, 2.60",
    "4.00, 5.20",
    "5.00, 6.50",
    "10.00, 13.00",
    "100.00, 130.00"
  })
  void calculatePriceShouldApplySoleSourcePremiumAcrossMarketValues(
      String marketPrice, String expectedPrice) {
    // act
    var result = policy.calculatePrice(new BigDecimal(marketPrice), null, PriceFloors.DEFAULT);

    // assert
    assertThat(result).isEqualByComparingTo(expectedPrice);
  }

  @ParameterizedTest
  @CsvSource({
    "1.00, 2.00, 1.30",
    "10.00, 12.00, 11.70",
    "10.00, 13.30, 12.95",
    "10.00, 13.35, 13.00",
    "10.00, 13.40, 13.00",
    "10.00, 20.00, 13.00",
    "100.00, 200.00, 130.00"
  })
  void calculatePriceShouldCapCompetitorUndercutAtThirtyPercentAboveMarket(
      String marketPrice, String lowestCompetitor, String expectedPrice) {
    // act
    var result =
        policy.calculatePrice(
            new BigDecimal(marketPrice), new BigDecimal(lowestCompetitor), PriceFloors.DEFAULT);

    // assert
    assertThat(result).isEqualByComparingTo(expectedPrice);
  }

  @Test
  void calculatePriceShouldUndercutLowestCompetitorWithoutSoleSourcePremium() {
    // arrange
    var lowestCompetitor = new BigDecimal("5.00");

    // act
    var result =
        policy.calculatePrice(new BigDecimal("5.00"), lowestCompetitor, PriceFloors.DEFAULT);

    // assert
    assertThat(result).isEqualByComparingTo("4.85");
  }

  @Test
  void calculatePriceShouldUseNinetyPercentOfMarketWhenCompetitorIsDeeplyDiscounted() {
    // arrange
    var marketPrice = new BigDecimal("10.00");
    var lowestCompetitor = new BigDecimal("4.00");

    // act
    var result = policy.calculatePrice(marketPrice, lowestCompetitor, PriceFloors.DEFAULT);

    // assert
    assertThat(result).isEqualByComparingTo("9.00");
  }

  @Test
  void calculatePriceShouldClampUndercutAtNinetyPercentOfMarket() {
    // arrange
    var marketPrice = new BigDecimal("10.00");

    // act
    var atFloor = policy.calculatePrice(marketPrice, new BigDecimal("9.00"), PriceFloors.DEFAULT);
    var justAboveFloor =
        policy.calculatePrice(marketPrice, new BigDecimal("9.10"), PriceFloors.DEFAULT);
    var aboveFloor =
        policy.calculatePrice(marketPrice, new BigDecimal("9.50"), PriceFloors.DEFAULT);

    // assert
    assertThat(atFloor).isEqualByComparingTo("9.00");
    assertThat(justAboveFloor).isEqualByComparingTo("9.00");
    assertThat(aboveFloor).isEqualByComparingTo("9.25");
  }

  @Test
  void calculatePriceShouldUseNinetyFivePercentFloorOnlyAboveFiftyDollars() {
    // arrange
    var lowestCompetitor = new BigDecimal("40.00");

    // act
    var belowThreshold =
        policy.calculatePrice(new BigDecimal("49.99"), lowestCompetitor, PriceFloors.DEFAULT);
    var atThreshold =
        policy.calculatePrice(new BigDecimal("50.00"), lowestCompetitor, PriceFloors.DEFAULT);
    var aboveThreshold =
        policy.calculatePrice(new BigDecimal("50.01"), lowestCompetitor, PriceFloors.DEFAULT);
    var highValue =
        policy.calculatePrice(new BigDecimal("100.00"), lowestCompetitor, PriceFloors.DEFAULT);

    // assert
    assertThat(belowThreshold).isEqualByComparingTo("45.00");
    assertThat(atThreshold).isEqualByComparingTo("45.00");
    assertThat(aboveThreshold).isEqualByComparingTo("47.50");
    assertThat(highValue).isEqualByComparingTo("95.00");
  }

  @Test
  void calculatePriceShouldClampHighValueUndercutAtNinetyFivePercentOfMarket() {
    // arrange
    var marketPrice = new BigDecimal("100.00");

    // act
    var atFloor = policy.calculatePrice(marketPrice, new BigDecimal("95.00"), PriceFloors.DEFAULT);
    var justAboveFloor =
        policy.calculatePrice(marketPrice, new BigDecimal("96.00"), PriceFloors.DEFAULT);
    var aboveFloor =
        policy.calculatePrice(marketPrice, new BigDecimal("100.00"), PriceFloors.DEFAULT);
    var raisedFloor =
        policy.calculatePrice(marketPrice, new BigDecimal("95.00"), new BigDecimal("98.00"));

    // assert
    assertThat(atFloor).isEqualByComparingTo("95.00");
    assertThat(justAboveFloor).isEqualByComparingTo("95.00");
    assertThat(aboveFloor).isEqualByComparingTo("97.50");
    assertThat(raisedFloor).isEqualByComparingTo("98.00");
  }

  @Test
  void calculatePriceShouldApplyFloorAfterBenchmarkRounding() {
    // arrange
    var lowestCompetitor = new BigDecimal("0.20");

    // act
    var defaultFloor =
        policy.calculatePrice(new BigDecimal("0.20"), lowestCompetitor, PriceFloors.DEFAULT);
    var lowerFloor =
        policy.calculatePrice(new BigDecimal("0.20"), lowestCompetitor, new BigDecimal("0.10"));
    var zeroFloor =
        policy.calculatePrice(new BigDecimal("0.20"), lowestCompetitor, BigDecimal.ZERO);
    var raisedFloor = policy.calculatePrice(new BigDecimal("1.00"), null, new BigDecimal("1.40"));
    var centValuedFloor =
        policy.calculatePrice(new BigDecimal("0.25"), null, new BigDecimal("0.37"));
    var competitorWithRaisedFloor =
        policy.calculatePrice(
            new BigDecimal("10.00"), new BigDecimal("9.50"), new BigDecimal("11.00"));
    var cappedCompetitorWithRaisedFloor =
        policy.calculatePrice(
            new BigDecimal("10.00"), new BigDecimal("20.00"), new BigDecimal("14.00"));

    // assert
    assertThat(defaultFloor).isEqualByComparingTo("0.25");
    assertThat(lowerFloor).isEqualByComparingTo("0.20");
    assertThat(zeroFloor).isEqualByComparingTo("0.20");
    assertThat(raisedFloor).isEqualByComparingTo("1.40");
    assertThat(centValuedFloor).isEqualByComparingTo("0.37");
    assertThat(competitorWithRaisedFloor).isEqualByComparingTo("11.00");
    assertThat(cappedCompetitorWithRaisedFloor).isEqualByComparingTo("14.00");
  }

  @Test
  void calculatePriceShouldApplyFloorsBelowTheIntakeThreshold() {
    // arrange
    var marketPrice = new BigDecimal("0.10");

    // act
    var defaultFloor = policy.calculatePrice(marketPrice, null, PriceFloors.DEFAULT);
    var lowerFloor = policy.calculatePrice(marketPrice, null, new BigDecimal("0.05"));
    var zeroFloor = policy.calculatePrice(marketPrice, null, BigDecimal.ZERO);
    var centValuedFloor = policy.calculatePrice(marketPrice, null, new BigDecimal("0.13"));

    // assert
    assertThat(defaultFloor).isEqualByComparingTo("0.25");
    assertThat(lowerFloor).isEqualByComparingTo("0.15");
    assertThat(zeroFloor).isEqualByComparingTo("0.15");
    assertThat(centValuedFloor).isEqualByComparingTo("0.15");
  }

  @Test
  void calculatePriceShouldComputeCompetitorTicks() {
    // arrange
    var smallCompetitor = new BigDecimal("1.00");
    var largeCompetitor = new BigDecimal("10.00");

    // act
    var smallPrice =
        policy.calculatePrice(new BigDecimal("1.00"), smallCompetitor, PriceFloors.DEFAULT);
    var largePrice =
        policy.calculatePrice(new BigDecimal("10.00"), largeCompetitor, PriceFloors.DEFAULT);

    // assert
    assertThat(smallPrice).isEqualByComparingTo("0.95");
    assertThat(largePrice).isEqualByComparingTo("9.75");
  }
}
