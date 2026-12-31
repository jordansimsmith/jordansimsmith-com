package com.jordansimsmith.tcginventory.pricing.server;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.jspecify.annotations.Nullable;

public class PricingPolicy {
  private static final BigDecimal PRICE_INCREMENT = new BigDecimal("0.05");
  private static final BigDecimal TICK_RATE = new BigDecimal("0.025");
  private static final BigDecimal MARKET_FLOOR_RATE = new BigDecimal("0.90");
  private static final BigDecimal HIGH_VALUE_MARKET_FLOOR_RATE = new BigDecimal("0.95");
  private static final BigDecimal HIGH_VALUE_MARKET_THRESHOLD = new BigDecimal("50.00");
  private static final BigDecimal MARKET_CEILING_RATE = new BigDecimal("1.30");

  public BigDecimal calculatePrice(
      BigDecimal marketPrice, @Nullable BigDecimal lowestCompetitor, BigDecimal priceFloor) {
    var benchmark = selectBenchmark(marketPrice, lowestCompetitor);
    return roundToIncrement(benchmark).max(priceFloor);
  }

  private BigDecimal selectBenchmark(
      BigDecimal marketPrice, @Nullable BigDecimal lowestCompetitor) {
    var marketCeiling = marketPrice.multiply(MARKET_CEILING_RATE);
    if (lowestCompetitor != null) {
      var tick = computeTick(lowestCompetitor);
      var marketFloorRate =
          marketPrice.compareTo(HIGH_VALUE_MARKET_THRESHOLD) > 0
              ? HIGH_VALUE_MARKET_FLOOR_RATE
              : MARKET_FLOOR_RATE;
      return lowestCompetitor
          .subtract(tick)
          .max(marketPrice.multiply(marketFloorRate))
          .min(marketCeiling);
    }

    return marketCeiling;
  }

  private BigDecimal computeTick(BigDecimal lowestCompetitor) {
    var rawTick = lowestCompetitor.multiply(TICK_RATE);
    var roundedTick = roundToIncrement(rawTick);
    return roundedTick.max(PRICE_INCREMENT);
  }

  private BigDecimal roundToIncrement(BigDecimal value) {
    return value.divide(PRICE_INCREMENT, 0, RoundingMode.HALF_UP).multiply(PRICE_INCREMENT);
  }
}
