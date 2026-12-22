package com.jordansimsmith.tcginventory.pricing.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class PricingPolicyTest {
  private PricingPolicy policy;

  @BeforeEach
  void setUp() {
    policy = new PricingPolicy();
  }

  @Test
  void calculatePriceShouldApplySoleSourcePremiumOnlyAtFiveDollarsAndAbove() {
    // assert
    assertPrice("0.25", "0.25");
    assertPrice("0.74", "0.75");
    assertPrice("0.76", "0.75");
    assertPrice("0.87", "0.85");
    assertPrice("0.875", "0.90");
    assertPrice("0.88", "0.90");
    assertPrice("1.00", "1.00");
    assertPrice("1.99", "2.00");
    assertPrice("2.00", "2.00");
    assertPrice("3.20", "3.20");
    assertPrice("4.99", "5.00");
    assertPrice("5.00", "6.50");
    assertPrice("5.01", "6.50");
    assertPrice("10.00", "13.00");
    assertPrice("100.00", "130.00");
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
    var raisedFloor = policy.calculatePrice(new BigDecimal("1.00"), null, new BigDecimal("1.10"));
    var centValuedFloor =
        policy.calculatePrice(new BigDecimal("0.25"), null, new BigDecimal("0.27"));
    var competitorWithRaisedFloor =
        policy.calculatePrice(
            new BigDecimal("10.00"), new BigDecimal("9.50"), new BigDecimal("11.00"));

    // assert
    assertThat(defaultFloor).isEqualByComparingTo("0.25");
    assertThat(lowerFloor).isEqualByComparingTo("0.20");
    assertThat(zeroFloor).isEqualByComparingTo("0.20");
    assertThat(raisedFloor).isEqualByComparingTo("1.10");
    assertThat(centValuedFloor).isEqualByComparingTo("0.27");
    assertThat(competitorWithRaisedFloor).isEqualByComparingTo("11.00");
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
    assertThat(lowerFloor).isEqualByComparingTo("0.10");
    assertThat(zeroFloor).isEqualByComparingTo("0.10");
    assertThat(centValuedFloor).isEqualByComparingTo("0.13");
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

  private void assertPrice(String marketPrice, String expectedPrice) {
    var result = policy.calculatePrice(new BigDecimal(marketPrice), null, PriceFloors.DEFAULT);
    assertThat(result).isEqualByComparingTo(expectedPrice);
  }
}
