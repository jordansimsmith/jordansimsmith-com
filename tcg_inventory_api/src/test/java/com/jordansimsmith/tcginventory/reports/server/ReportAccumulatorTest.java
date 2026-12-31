package com.jordansimsmith.tcginventory.reports.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.tcginventory.inventory.client.Condition;
import com.jordansimsmith.tcginventory.inventory.client.Sku;
import com.jordansimsmith.tcginventory.inventory.client.Unit;
import com.jordansimsmith.tcginventory.inventory.client.UnitStatus;
import com.jordansimsmith.tcginventory.orders.client.OrderState;
import com.jordansimsmith.tcginventory.orders.client.OrderSummary;
import com.jordansimsmith.tcginventory.orders.client.OrderSummaryRow;
import com.jordansimsmith.tcginventory.reports.client.ReportPayload;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class ReportAccumulatorTest {
  private static final ZoneId AUCKLAND = ZoneId.of("Pacific/Auckland");
  private static final Instant GENERATION_TIME = Instant.ofEpochSecond(1700000000);

  @Test
  void addSkuShouldUseInventoryPrice() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku = createSku("sku1", "1.00");
    var units = List.of(createUnit("in_stock"));

    // act
    accumulator.addSku(sku, units);

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("1.00");
    assertThat(totals.inStockUnits()).isEqualTo(1);
  }

  @Test
  void addSkuShouldUseZeroInventoryPrice() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku = createSku("sku1", "0.00");
    var units = List.of(createUnit("in_stock"));

    // act
    accumulator.addSku(sku, units);

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("0.00");
    assertThat(totals.unpricedUnits()).isZero();
  }

  @Test
  void addSkuShouldCountUnpricedUnitsWhenInventoryPriceIsNull() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku = createSku("sku1", null);
    var units = List.of(createUnit("in_stock"), createUnit("in_stock"));

    // act
    accumulator.addSku(sku, units);

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("0");
    assertThat(totals.unpricedUnits()).isEqualTo(2);
    assertThat(totals.inStockUnits()).isEqualTo(2);
  }

  @Test
  void addSkuShouldCountReservedUnitsOnlyInReservedCount() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku = createSku("sku1", "5.00");
    var units = List.of(createUnit("in_stock"), createUnit("reserved"), createUnit("reserved"));

    // act
    accumulator.addSku(sku, units);

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("5.00");
    assertThat(totals.inStockUnits()).isEqualTo(1);
    assertThat(totals.reservedUnits()).isEqualTo(2);
  }

  @Test
  void addSkuShouldExcludeRemovedUnitsFromEverything() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku = createSku("sku1", "3.00");
    var units = List.of(createUnit("in_stock"), createUnit("removed"), createUnit("sold"));

    // act
    accumulator.addSku(sku, units);

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("3.00");
    assertThat(totals.inStockUnits()).isEqualTo(1);
    assertThat(totals.soldUnits()).isEqualTo(1);
    assertThat(totals.reservedUnits()).isEqualTo(0);
    assertThat(totals.skuCount()).isEqualTo(1);
  }

  @Test
  void addOrderShouldOnlyCountPaidOrders() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    addOrder(accumulator, createOrder("to_pick", "10.50"));
    addOrder(accumulator, createOrder("confirming_pull", "3.00"));
    addOrder(accumulator, createOrder("picked", "4.00"));
    addOrder(accumulator, createOrder("fulfilling", "2.50"));
    addOrder(accumulator, createOrder("fulfilled", "5.25"));
    addOrder(accumulator, createOrder("awaiting_payment", "100.00"));
    addOrder(accumulator, createOrder("voided", "20.00"));

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.revenueToDate()).isEqualTo("25.25");
  }

  @Test
  void addOrderShouldExcludeShippingFromRevenue() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    addOrder(
        accumulator, createOrder("fulfilled", "19.50", "12.00", Instant.ofEpochSecond(1700000000)));

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.revenueToDate()).isEqualTo("12.00");
  }

  @Test
  void toTotalsShouldReturnZeroesWhenEmpty() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    var totals = accumulator.toTotals();

    // assert
    assertThat(totals.inventoryValue()).isEqualTo("0");
    assertThat(totals.inStockUnits()).isEqualTo(0);
    assertThat(totals.skuCount()).isEqualTo(0);
    assertThat(totals.reservedUnits()).isEqualTo(0);
    assertThat(totals.soldUnits()).isEqualTo(0);
    assertThat(totals.revenueToDate()).isEqualTo("0");
    assertThat(totals.unpricedUnits()).isEqualTo(0);
  }

  @Test
  void addSkuShouldAccumulateValueAcrossMultipleSkus() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku1 = createSku("sku1", "1.50");
    var sku2 = createSku("sku2", "2.50");

    // act
    accumulator.addSku(sku1, List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(sku2, List.of(createUnit("in_stock")));

    // assert
    var totals = accumulator.toTotals();
    assertThat(totals.inventoryValue()).isEqualTo("5.50");
    assertThat(totals.inStockUnits()).isEqualTo(3);
    assertThat(totals.skuCount()).isEqualTo(2);
  }

  @Test
  void uniqueCardNamesCountShouldDeduplicateInStockSkus() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var firstPrinting = createSku("sku1", "1.50", "set1", "Set One", "Lightning Bolt");
    var secondPrinting = createSku("sku2", "2.50", "set2", "Set Two", "Lightning Bolt");
    var soldOutCard = createSku("sku3", "3.50", "set3", "Set Three", "Opt");

    // act
    accumulator.addSku(firstPrinting, List.of(createUnit("in_stock")));
    accumulator.addSku(secondPrinting, List.of(createUnit("in_stock")));
    accumulator.addSku(soldOutCard, List.of(createUnit("sold")));

    // assert
    assertThat(accumulator.uniqueCardNamesCount()).isEqualTo(1);
  }

  private static Sku createSku(String skuId, String price) {
    return createSku(skuId, price, "set1", "Set One");
  }

  private static Sku createSku(String skuId, String price, String setCode, String setName) {
    return createSku(skuId, price, setCode, setName, "Card " + skuId);
  }

  private static Sku createSku(
      String skuId, String price, String setCode, String setName, String name) {
    return createSku(skuId, price, setCode, setName, name, "1", "normal", Condition.NM);
  }

  private static Sku createSku(
      String skuId,
      String price,
      String setCode,
      String setName,
      String name,
      String collectorNumber,
      String finish,
      Condition condition) {
    return new Sku(
        skuId,
        "mtg",
        skuId,
        name,
        setCode,
        setName,
        collectorNumber,
        finish,
        condition,
        price == null ? null : new BigDecimal(price),
        null,
        0,
        0);
  }

  private static Unit createUnit(String status) {
    return createUnit(status, Instant.ofEpochSecond(1700000000), null);
  }

  private static Unit createUnit(String status, Instant createdAt) {
    return createUnit(status, createdAt, null);
  }

  private static Unit createUnit(String status, Instant createdAt, Instant updatedAt) {
    return new Unit(
        1,
        "A0-1",
        UnitStatus.valueOf(status.toUpperCase()),
        List.of(),
        createdAt.getEpochSecond(),
        updatedAt == null ? null : updatedAt.getEpochSecond(),
        null);
  }

  @Test
  void toTopSetsShouldReturnSetsOrderedByInStockUnitsDescending() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "a25", "Masters 25"),
        List.of(createUnit("in_stock"), createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "1.00", "cmr", "Commander Legends"), List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "1.00", "dom", "Dominaria"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(3);
    assertThat(topSets.get(0).setCode()).isEqualTo("a25");
    assertThat(topSets.get(0).setName()).isEqualTo("Masters 25");
    assertThat(topSets.get(0).inStockUnits()).isEqualTo(3);
    assertThat(topSets.get(1).setCode()).isEqualTo("dom");
    assertThat(topSets.get(1).inStockUnits()).isEqualTo(2);
    assertThat(topSets.get(2).setCode()).isEqualTo("cmr");
    assertThat(topSets.get(2).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toTopSetsShouldLimitToTenSets() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    for (int i = 0; i < 12; i++) {
      accumulator.addSku(
          createSku("sku" + i, "1.00", "set" + i, "Set " + i), List.of(createUnit("in_stock")));
    }

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(10);
  }

  @Test
  void toTopSetsShouldTieBreakBySetNameAscending() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "dom", "Dominaria"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "1.00", "a25", "Masters 25"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "1.00", "cmr", "Commander Legends"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(3);
    assertThat(topSets.get(0).setName()).isEqualTo("Commander Legends");
    assertThat(topSets.get(1).setName()).isEqualTo("Dominaria");
    assertThat(topSets.get(2).setName()).isEqualTo("Masters 25");
  }

  @Test
  void toTopSetsShouldAggregateAcrossMultipleSkusInSameSet() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "a25", "Masters 25"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "2.00", "a25", "Masters 25"),
        List.of(createUnit("in_stock"), createUnit("in_stock"), createUnit("in_stock")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(1);
    assertThat(topSets.get(0).setCode()).isEqualTo("a25");
    assertThat(topSets.get(0).inStockUnits()).isEqualTo(5);
  }

  @Test
  void toTopSetsShouldGroupMissingCodesBySetName() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", null, "Set Alpha"),
        List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "1.00", null, "Set Alpha"), List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "1.00", null, "Set Beta"), List.of(createUnit("in_stock")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(2);
    assertThat(topSets.get(0).setCode()).isNull();
    assertThat(topSets.get(0).setName()).isEqualTo("Set Alpha");
    assertThat(topSets.get(0).inStockUnits()).isEqualTo(3);
    assertThat(topSets.get(1).setName()).isEqualTo("Set Beta");
  }

  @Test
  void toTopSetsShouldExcludeNonInStockUnits() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "a25", "Masters 25"),
        List.of(
            createUnit("in_stock"),
            createUnit("reserved"),
            createUnit("sold"),
            createUnit("removed")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).hasSize(1);
    assertThat(topSets.get(0).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toTopSetsShouldReturnEmptyWhenNoInStockUnits() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "a25", "Masters 25"),
        List.of(createUnit("sold"), createUnit("removed")));

    // act
    var topSets = accumulator.toTopSets();

    // assert
    assertThat(topSets).isEmpty();
  }

  @Test
  void toPriceBucketsShouldPlacePrice025InFirstBucket() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "0.25"), List.of(createUnit("in_stock")));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets).hasSize(6);
    assertThat(buckets.get(0).label()).isEqualTo("Under $0.50");
    assertThat(buckets.get(0).inStockUnits()).isEqualTo(1);
    assertThat(buckets.get(1).inStockUnits()).isEqualTo(0);
  }

  @Test
  void toPriceBucketsShouldPlacePrice050InSecondBucket() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "0.50"), List.of(createUnit("in_stock")));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets.get(0).inStockUnits()).isEqualTo(0);
    assertThat(buckets.get(1).label()).isEqualTo("$0.50–under $1");
    assertThat(buckets.get(1).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toPriceBucketsShouldPlacePrice1000InLastBucket() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "10.00"), List.of(createUnit("in_stock")));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets.get(4).inStockUnits()).isEqualTo(0);
    assertThat(buckets.get(5).label()).isEqualTo("$10+");
    assertThat(buckets.get(5).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toPriceBucketsShouldEmitAllBucketsEvenWhenEmpty() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets).hasSize(6);
    assertThat(buckets.get(0).label()).isEqualTo("Under $0.50");
    assertThat(buckets.get(1).label()).isEqualTo("$0.50–under $1");
    assertThat(buckets.get(2).label()).isEqualTo("$1–under $2");
    assertThat(buckets.get(3).label()).isEqualTo("$2–under $5");
    assertThat(buckets.get(4).label()).isEqualTo("$5–under $10");
    assertThat(buckets.get(5).label()).isEqualTo("$10+");
    for (var bucket : buckets) {
      assertThat(bucket.inStockUnits()).isEqualTo(0);
      assertThat(bucket.soldUnits()).isZero();
      assertThat(bucket.sellThroughPercentage()).isNull();
    }
  }

  @Test
  void toPriceBucketsShouldExcludeUnpricedUnits() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", null), List.of(createUnit("in_stock"), createUnit("in_stock")));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    for (var bucket : buckets) {
      assertThat(bucket.inStockUnits()).isEqualTo(0);
    }
  }

  @Test
  void toPriceBucketsShouldDistributeAcrossMultipleBuckets() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "0.30"), List.of(createUnit("in_stock")));
    accumulator.addSku(createSku("sku2", "0.75"), List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "1.50"), List.of(createUnit("in_stock"), createUnit("in_stock")));
    accumulator.addSku(createSku("sku4", "3.00"), List.of(createUnit("in_stock")));
    accumulator.addSku(createSku("sku5", "7.50"), List.of(createUnit("in_stock")));
    accumulator.addSku(createSku("sku6", "15.00"), List.of(createUnit("in_stock")));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets.get(0).inStockUnits()).isEqualTo(1);
    assertThat(buckets.get(1).inStockUnits()).isEqualTo(1);
    assertThat(buckets.get(2).inStockUnits()).isEqualTo(2);
    assertThat(buckets.get(3).inStockUnits()).isEqualTo(1);
    assertThat(buckets.get(4).inStockUnits()).isEqualTo(1);
    assertThat(buckets.get(5).inStockUnits()).isEqualTo(1);
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-31T10:59:59Z, 2026-11",
    "2026-12-31T11:00:00Z, 2026-12",
    "2027-01-31T10:59:59Z, 2026-12",
    "2027-01-31T11:00:00Z, 2027-01",
    "2026-09-30T10:59:59Z, 2026-08",
    "2026-09-30T11:00:00Z, 2026-09"
  })
  void getSellThroughMonthShouldUseLastCompletedAucklandMonth(
      String generationTime, String expectedMonth) {
    // arrange
    var accumulator = new ReportAccumulator(Instant.parse(generationTime));

    // act
    var month = accumulator.getSellThroughMonth();

    // assert
    assertThat(month).isEqualTo(expectedMonth);
  }

  @Test
  void toPriceBucketsShouldCalculateSellThroughFromOpeningInventoryAndMonthlyIntake() {
    // arrange
    var accumulator = new ReportAccumulator(Instant.parse("2027-01-05T00:00:00Z"));
    var openingCreatedAt = Instant.parse("2026-10-01T00:00:00Z");
    var decemberStart = Instant.parse("2026-11-30T11:00:00Z");
    var januaryStart = Instant.parse("2026-12-31T11:00:00Z");
    accumulator.addSku(
        createSku("sku1", "0.40"),
        List.of(
            createUnit("in_stock", openingCreatedAt),
            createUnit("reserved", openingCreatedAt),
            createUnit("sold", openingCreatedAt, decemberStart),
            createUnit("sold", decemberStart, januaryStart.minusSeconds(1)),
            createUnit("sold", openingCreatedAt, januaryStart),
            createUnit("sold", openingCreatedAt, decemberStart.minusSeconds(1)),
            createUnit("in_stock", decemberStart),
            createUnit("in_stock", januaryStart),
            createUnit("removed", openingCreatedAt)));
    accumulator.addSku(
        createSku("sku2", "0.50"), List.of(createUnit("reserved", openingCreatedAt)));
    accumulator.addSku(createSku("sku3", "1.00"), List.of(createUnit("in_stock", januaryStart)));
    accumulator.addSku(
        createSku("unpriced", null),
        List.of(
            createUnit("in_stock", openingCreatedAt),
            createUnit("sold", openingCreatedAt, decemberStart)));

    // act
    var buckets = accumulator.toPriceBuckets();

    // assert
    assertThat(buckets.get(0))
        .isEqualTo(new ReportPayload.PriceBucket("Under $0.50", 3, 2, "33.33"));
    assertThat(buckets.get(1))
        .isEqualTo(new ReportPayload.PriceBucket("$0.50–under $1", 0, 0, "0.00"));
    assertThat(buckets.get(2)).isEqualTo(new ReportPayload.PriceBucket("$1–under $2", 1, 0, null));
  }

  @Test
  void toTopHitsShouldOrderByPriceDescending() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00", "a25", "Masters 25", "Cheap Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "10.00", "a25", "Masters 25", "Expensive Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "5.00", "a25", "Masters 25", "Mid Card"),
        List.of(createUnit("in_stock")));

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(3);
    assertThat(topHits.get(0).name()).isEqualTo("Expensive Card");
    assertThat(topHits.get(0).price()).isEqualTo("10.00");
    assertThat(topHits.get(1).name()).isEqualTo("Mid Card");
    assertThat(topHits.get(1).price()).isEqualTo("5.00");
    assertThat(topHits.get(2).name()).isEqualTo("Cheap Card");
    assertThat(topHits.get(2).price()).isEqualTo("1.00");
  }

  @Test
  void toTopHitsShouldTieBreakByNameAscending() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "5.00", "a25", "Masters 25", "Zebra Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "5.00", "a25", "Masters 25", "Alpha Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku3", "5.00", "a25", "Masters 25", "Middle Card"),
        List.of(createUnit("in_stock")));

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(3);
    assertThat(topHits.get(0).name()).isEqualTo("Alpha Card");
    assertThat(topHits.get(1).name()).isEqualTo("Middle Card");
    assertThat(topHits.get(2).name()).isEqualTo("Zebra Card");
  }

  @Test
  void toTopHitsShouldLimitToTen() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    for (int i = 0; i < 12; i++) {
      accumulator.addSku(
          createSku("sku" + i, String.valueOf(i + 1) + ".00", "a25", "Masters 25"),
          List.of(createUnit("in_stock")));
    }

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(10);
    assertThat(topHits.get(0).price()).isEqualTo("12.00");
    assertThat(topHits.get(9).price()).isEqualTo("3.00");
  }

  @Test
  void toTopHitsShouldExcludeUnpricedSkus() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "5.00", "a25", "Masters 25", "Priced Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", null, "a25", "Masters 25", "Unpriced Card"),
        List.of(createUnit("in_stock")));

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(1);
    assertThat(topHits.get(0).name()).isEqualTo("Priced Card");
  }

  @Test
  void toTopHitsShouldExcludeSkusWithZeroInStockUnits() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "5.00", "a25", "Masters 25", "In Stock Card"),
        List.of(createUnit("in_stock")));
    accumulator.addSku(
        createSku("sku2", "10.00", "a25", "Masters 25", "All Reserved Card"),
        List.of(createUnit("reserved"), createUnit("sold")));

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(1);
    assertThat(topHits.get(0).name()).isEqualTo("In Stock Card");
  }

  @Test
  void toTopHitsShouldIncludeIdentityFieldsAndInStockCount() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var sku =
        createSku(
            "my-sku-id",
            "7.50",
            "mh2",
            "Modern Horizons 2",
            "Ragavan",
            "138",
            "foil",
            Condition.LP);
    accumulator.addSku(sku, List.of(createUnit("in_stock"), createUnit("in_stock")));

    // act
    var topHits = accumulator.toTopHits();

    // assert
    assertThat(topHits).hasSize(1);
    var hit = topHits.get(0);
    assertThat(hit.skuId()).isEqualTo("my-sku-id");
    assertThat(hit.name()).isEqualTo("Ragavan");
    assertThat(hit.setCode()).isEqualTo("mh2");
    assertThat(hit.setName()).isEqualTo("Modern Horizons 2");
    assertThat(hit.collectorNumber()).isEqualTo("138");
    assertThat(hit.finish()).isEqualTo("foil");
    assertThat(hit.condition()).isEqualTo("LP");
    assertThat(hit.price()).isEqualTo("7.50");
    assertThat(hit.inStockUnits()).isEqualTo(2);
  }

  @Test
  void toAgingBandsShouldPlaceZeroDaysInFirstBand() {
    // arrange
    var generationTime = GENERATION_TIME;
    var accumulator = new ReportAccumulator(generationTime);
    var unitCreatedAt = generationTime;
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(0).label()).isEqualTo("0-30 days");
    assertThat(bands.get(0).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toAgingBandsShouldPlaceThirtyDaysInFirstBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(30);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(0).inStockUnits()).isEqualTo(1);
    assertThat(bands.get(1).inStockUnits()).isEqualTo(0);
  }

  @Test
  void toAgingBandsShouldPlaceThirtyOneDaysInSecondBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(31);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(0).inStockUnits()).isEqualTo(0);
    assertThat(bands.get(1).label()).isEqualTo("31-90 days");
    assertThat(bands.get(1).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toAgingBandsShouldPlaceNinetyDaysInSecondBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(90);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(1).inStockUnits()).isEqualTo(1);
    assertThat(bands.get(2).inStockUnits()).isEqualTo(0);
  }

  @Test
  void toAgingBandsShouldPlaceNinetyOneDaysInThirdBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(91);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(1).inStockUnits()).isEqualTo(0);
    assertThat(bands.get(2).label()).isEqualTo("91-180 days");
    assertThat(bands.get(2).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toAgingBandsShouldPlaceOneHundredEightyDaysInThirdBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(180);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(2).inStockUnits()).isEqualTo(1);
    assertThat(bands.get(3).inStockUnits()).isEqualTo(0);
  }

  @Test
  void toAgingBandsShouldPlaceOneHundredEightyOneDaysInFourthBand() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(181);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("in_stock", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(2).inStockUnits()).isEqualTo(0);
    assertThat(bands.get(3).label()).isEqualTo("180+ days");
    assertThat(bands.get(3).inStockUnits()).isEqualTo(1);
  }

  @Test
  void toAgingBandsShouldEmitAllFourBandsWhenEmpty() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands).hasSize(4);
    assertThat(bands.get(0).label()).isEqualTo("0-30 days");
    assertThat(bands.get(1).label()).isEqualTo("31-90 days");
    assertThat(bands.get(2).label()).isEqualTo("91-180 days");
    assertThat(bands.get(3).label()).isEqualTo("180+ days");
    for (var band : bands) {
      assertThat(band.inStockUnits()).isEqualTo(0);
    }
  }

  @Test
  void toAgingBandsShouldOnlyCountInStockUnits() {
    // arrange
    var generationDate = GENERATION_TIME.atZone(AUCKLAND).toLocalDate();
    var unitDate = generationDate.minusDays(10);
    var unitCreatedAt = unitDate.atStartOfDay(AUCKLAND).toInstant();
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(
            createUnit("in_stock", unitCreatedAt),
            createUnit("reserved", unitCreatedAt),
            createUnit("sold", unitCreatedAt),
            createUnit("removed", unitCreatedAt)));

    // act
    var bands = accumulator.toAgingBands();

    // assert
    assertThat(bands.get(0).inStockUnits()).isEqualTo(1);
  }

  private static OrderSummary createOrder(String status, String totalPrice) {
    return createOrder(status, totalPrice, Instant.ofEpochSecond(1700000000));
  }

  private static OrderSummary createOrder(String status, String totalPrice, Instant createdAt) {
    return createOrder(status, totalPrice, totalPrice, createdAt);
  }

  private static OrderSummary createOrder(
      String status, String totalPrice, String itemsTotal, Instant createdAt) {
    return new OrderSummary(
        "order",
        null,
        OrderState.valueOf(status.toUpperCase(Locale.ROOT)),
        createdAt.getEpochSecond(),
        null,
        totalPrice,
        itemsTotal,
        null,
        1,
        List.of(new OrderSummaryRow("sku", itemsTotal)));
  }

  private static void addOrder(ReportAccumulator accumulator, OrderSummary order) {
    accumulator.addOrder(order);
  }

  @Test
  void toRevenueByMonthShouldIncludePaidOrdersOnly() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    // 2023-11-14 in Pacific/Auckland
    var nov2023 = Instant.ofEpochSecond(1700000000);

    // act
    addOrder(accumulator, createOrder("to_pick", "10.50", nov2023));
    addOrder(accumulator, createOrder("fulfilled", "5.25", nov2023));
    addOrder(accumulator, createOrder("awaiting_payment", "100.00", nov2023));
    addOrder(accumulator, createOrder("voided", "20.00", nov2023));
    addOrder(accumulator, createOrder("reserving", "30.00", nov2023));

    // assert
    var result = accumulator.toRevenueByMonth();
    assertThat(result).hasSize(1);
    assertThat(result.get(0).month()).isEqualTo("2023-11");
    assertThat(result.get(0).revenue()).isEqualTo("15.75");
    assertThat(result.get(0).orderCount()).isEqualTo(2);
  }

  @Test
  void toRevenueByMonthShouldAggregateOrdersInSameMonth() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    // both in November 2023 NZ time
    var earlyNov = Instant.ofEpochSecond(1698800000);
    var lateNov = Instant.ofEpochSecond(1700000000);

    // act
    addOrder(accumulator, createOrder("fulfilled", "10.00", earlyNov));
    addOrder(accumulator, createOrder("fulfilled", "5.50", lateNov));
    addOrder(accumulator, createOrder("to_pick", "3.25", lateNov));

    // assert
    var result = accumulator.toRevenueByMonth();
    assertThat(result).hasSize(1);
    assertThat(result.get(0).month()).isEqualTo("2023-11");
    assertThat(result.get(0).revenue()).isEqualTo("18.75");
    assertThat(result.get(0).orderCount()).isEqualTo(3);
  }

  @Test
  void toRevenueByMonthShouldIncludeZeroMonthsBetweenPaidOrders() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    // March 2023
    var march = Instant.parse("2023-03-15T00:00:00Z");
    // January 2023
    var january = Instant.parse("2023-01-10T00:00:00Z");
    // November 2023
    var november = Instant.ofEpochSecond(1700000000);

    // act (add in non-chronological order)
    addOrder(accumulator, createOrder("fulfilled", "5.00", march));
    addOrder(accumulator, createOrder("fulfilled", "3.00", january));
    addOrder(accumulator, createOrder("fulfilled", "7.00", november));

    // assert
    var result = accumulator.toRevenueByMonth();
    assertThat(result).hasSize(11);
    assertThat(result.get(0).month()).isEqualTo("2023-01");
    assertThat(result.get(0).revenue()).isEqualTo("3.00");
    assertThat(result.get(1).month()).isEqualTo("2023-02");
    assertThat(result.get(1).revenue()).isEqualTo("0");
    assertThat(result.get(1).orderCount()).isZero();
    assertThat(result.get(2).month()).isEqualTo("2023-03");
    assertThat(result.get(2).revenue()).isEqualTo("5.00");
    assertThat(result.get(10).month()).isEqualTo("2023-11");
    assertThat(result.get(10).revenue()).isEqualTo("7.00");
  }

  @Test
  void toRevenueByMonthShouldIncludeZeroMonthsThroughGenerationMonthAcrossYearBoundary() {
    // arrange
    var accumulator = new ReportAccumulator(Instant.parse("2023-01-31T12:00:00Z"));
    accumulator.addOrder(createOrder("fulfilled", "3.00", Instant.parse("2022-12-15T00:00:00Z")));

    // act
    var result = accumulator.toRevenueByMonth();

    // assert
    assertThat(result)
        .containsExactly(
            new ReportPayload.RevenueByMonth("2022-12", "3.00", 1),
            new ReportPayload.RevenueByMonth("2023-01", "0", 0),
            new ReportPayload.RevenueByMonth("2023-02", "0", 0));
  }

  @Test
  void toRevenueByMonthShouldReturnEmptyWhenNoOrders() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    var result = accumulator.toRevenueByMonth();

    // assert
    assertThat(result).isEmpty();
  }

  @Test
  void toRevenueByMonthShouldSumRevenueCorrectlyAsBigDecimal() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var instant = Instant.ofEpochSecond(1700000000);

    // act
    addOrder(accumulator, createOrder("fulfilled", "0.10", instant));
    addOrder(accumulator, createOrder("fulfilled", "0.20", instant));

    // assert
    var result = accumulator.toRevenueByMonth();
    assertThat(result).hasSize(1);
    assertThat(result.get(0).revenue()).isEqualTo("0.30");
  }

  @Test
  void toRevenueByMonthShouldLimitToLastTwelveMonthsAndPreserveLifetimeRevenue() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addOrder(createOrder("fulfilled", "10.00", Instant.parse("2022-11-30T10:59:59Z")));
    accumulator.addOrder(createOrder("fulfilled", "20.00", Instant.parse("2022-11-30T11:00:00Z")));
    accumulator.addOrder(createOrder("fulfilled", "30.00", Instant.parse("2023-10-31T11:00:00Z")));
    accumulator.addOrder(createOrder("fulfilled", "40.00", Instant.parse("2023-11-30T11:00:00Z")));

    // act
    var result = accumulator.toRevenueByMonth();

    // assert
    assertThat(result).hasSize(12);
    assertThat(result.get(0)).isEqualTo(new ReportPayload.RevenueByMonth("2022-12", "20.00", 1));
    assertThat(result.get(1)).isEqualTo(new ReportPayload.RevenueByMonth("2023-01", "0", 0));
    assertThat(result.get(11)).isEqualTo(new ReportPayload.RevenueByMonth("2023-11", "30.00", 1));
    assertThat(accumulator.toTotals().revenueToDate()).isEqualTo("100.00");
  }

  @Test
  void toRevenueByMonthShouldShowZeroMonthsWhenAllOrdersPrecedeWindow() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addOrder(createOrder("fulfilled", "10.00", Instant.parse("2022-11-01T00:00:00Z")));

    // act
    var result = accumulator.toRevenueByMonth();

    // assert
    assertThat(result).hasSize(12);
    assertThat(result.get(0).month()).isEqualTo("2022-12");
    assertThat(result.get(11).month()).isEqualTo("2023-11");
    assertThat(result)
        .allSatisfy(
            month -> {
              assertThat(month.revenue()).isEqualTo("0");
              assertThat(month.orderCount()).isZero();
            });
  }

  @Test
  void toIntakeVsSalesByMonthShouldCountAllNonRemovedStatusesAsAdded() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var createdAt = Instant.ofEpochSecond(1700000000);
    var soldAt = Instant.ofEpochSecond(1700100000);
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(
            createUnit("in_stock", createdAt),
            createUnit("reserved", createdAt),
            createUnit("sold", createdAt, soldAt),
            createUnit("removed", createdAt)));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result).containsExactly(new ReportPayload.IntakeVsSalesByMonth("2023-11", 3, 1));
  }

  @Test
  void toIntakeVsSalesByMonthShouldBucketSoldUnitsByUpdatedAtNotCreatedAt() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    var createdAt = Instant.parse("2023-10-05T22:00:00Z");
    var soldAt = Instant.ofEpochSecond(1700000000);
    accumulator.addSku(createSku("sku1", "1.00"), List.of(createUnit("sold", createdAt, soldAt)));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result)
        .containsExactly(
            new ReportPayload.IntakeVsSalesByMonth("2023-10", 1, 0),
            new ReportPayload.IntakeVsSalesByMonth("2023-11", 0, 1));
  }

  @Test
  void toIntakeVsSalesByMonthShouldAggregateAcrossWeeksUsingAucklandMonth() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(
            createUnit("in_stock", Instant.parse("2023-11-13T12:00:00Z")),
            createUnit("in_stock", Instant.parse("2023-10-31T11:00:00Z")),
            createUnit("in_stock", Instant.parse("2023-11-06T12:00:00Z"))));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result).containsExactly(new ReportPayload.IntakeVsSalesByMonth("2023-11", 3, 0));
  }

  @Test
  void toIntakeVsSalesByMonthShouldSortChronologicallyAndFillZeroMonthsThroughGenerationMonth() {
    // arrange
    var accumulator = new ReportAccumulator(Instant.parse("2023-11-30T11:00:00Z"));
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(
            createUnit("in_stock", Instant.parse("2023-11-05T12:00:00Z")),
            createUnit(
                "sold",
                Instant.parse("2023-08-31T12:00:00Z"),
                Instant.parse("2023-10-31T11:00:00Z"))));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result)
        .containsExactly(
            new ReportPayload.IntakeVsSalesByMonth("2023-09", 1, 0),
            new ReportPayload.IntakeVsSalesByMonth("2023-10", 0, 0),
            new ReportPayload.IntakeVsSalesByMonth("2023-11", 1, 1),
            new ReportPayload.IntakeVsSalesByMonth("2023-12", 0, 0));
  }

  @Test
  void toIntakeVsSalesByMonthShouldIncludeZeroMonthsAcrossYearBoundary() {
    // arrange
    var accumulator = new ReportAccumulator(Instant.parse("2024-01-31T11:00:00Z"));
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(createUnit("in_stock", Instant.parse("2023-12-24T11:30:00Z"))));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result)
        .containsExactly(
            new ReportPayload.IntakeVsSalesByMonth("2023-12", 1, 0),
            new ReportPayload.IntakeVsSalesByMonth("2024-01", 0, 0),
            new ReportPayload.IntakeVsSalesByMonth("2024-02", 0, 0));
  }

  @Test
  void toIntakeVsSalesByMonthShouldLimitToLastTwelveMonthsAndPreserveLifetimeTotals() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(
            createUnit(
                "sold",
                Instant.parse("2022-11-01T00:00:00Z"),
                Instant.parse("2022-11-30T10:59:59Z")),
            createUnit(
                "sold",
                Instant.parse("2022-11-01T00:00:00Z"),
                Instant.parse("2022-11-30T11:00:00Z")),
            createUnit("in_stock", Instant.parse("2022-11-30T11:00:00Z")),
            createUnit("in_stock", Instant.parse("2023-10-31T11:00:00Z")),
            createUnit("in_stock", Instant.parse("2023-11-30T11:00:00Z"))));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result).hasSize(12);
    assertThat(result.get(0)).isEqualTo(new ReportPayload.IntakeVsSalesByMonth("2022-12", 1, 1));
    assertThat(result.get(1)).isEqualTo(new ReportPayload.IntakeVsSalesByMonth("2023-01", 0, 0));
    assertThat(result.get(11)).isEqualTo(new ReportPayload.IntakeVsSalesByMonth("2023-11", 1, 0));
    assertThat(accumulator.toTotals().inStockUnits()).isEqualTo(3);
    assertThat(accumulator.toTotals().soldUnits()).isEqualTo(2);
  }

  @Test
  void toIntakeVsSalesByMonthShouldShowZeroMonthsWhenAllMovementPrecedesWindow() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);
    accumulator.addSku(
        createSku("sku1", "1.00"),
        List.of(createUnit("in_stock", Instant.parse("2022-11-01T00:00:00Z"))));

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result).hasSize(12);
    assertThat(result.get(0).month()).isEqualTo("2022-12");
    assertThat(result.get(11).month()).isEqualTo("2023-11");
    assertThat(result)
        .allSatisfy(
            month -> {
              assertThat(month.addedUnits()).isZero();
              assertThat(month.soldUnits()).isZero();
            });
  }

  @Test
  void toIntakeVsSalesByMonthShouldReturnEmptyWhenNoUnits() {
    // arrange
    var accumulator = new ReportAccumulator(GENERATION_TIME);

    // act
    var result = accumulator.toIntakeVsSalesByMonth();

    // assert
    assertThat(result).isEmpty();
  }
}
