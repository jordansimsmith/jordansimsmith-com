package com.jordansimsmith.tcginventory.reports.server;

import com.jordansimsmith.tcginventory.inventory.client.Sku;
import com.jordansimsmith.tcginventory.inventory.client.Unit;
import com.jordansimsmith.tcginventory.inventory.client.UnitStatus;
import com.jordansimsmith.tcginventory.orders.client.OrderState;
import com.jordansimsmith.tcginventory.orders.client.OrderSummary;
import com.jordansimsmith.tcginventory.reports.client.ReportPayload;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public class ReportAccumulator {
  private static final int TREND_MONTHS_LIMIT = 12;
  private static final int TOP_SETS_LIMIT = 10;
  private static final int TOP_HITS_LIMIT = 10;

  private static final ZoneId AUCKLAND = ZoneId.of("Pacific/Auckland");

  private static final BigDecimal BUCKET_0_50 = new BigDecimal("0.50");
  private static final BigDecimal BUCKET_1 = new BigDecimal("1");
  private static final BigDecimal BUCKET_2 = new BigDecimal("2");
  private static final BigDecimal BUCKET_5 = new BigDecimal("5");
  private static final BigDecimal BUCKET_10 = new BigDecimal("10");

  private static final String[] BUCKET_LABELS = {
    "$0.25-$0.50", "$0.50-$1", "$1-$2", "$2-$5", "$5-$10", "$10+"
  };

  private static final String[] AGING_LABELS = {
    "0-30 days", "31-90 days", "91-180 days", "180+ days"
  };

  private final LocalDate generationDate;

  private BigDecimal inventoryValue = BigDecimal.ZERO;
  private int inStockUnits = 0;
  private int skuCount = 0;
  private int reservedUnits = 0;
  private int soldUnits = 0;
  private BigDecimal revenueToDate = BigDecimal.ZERO;
  private int unpricedUnits = 0;

  private final int[] priceBucketCounts = new int[6];
  private final int[] agingBandCounts = new int[4];
  private final Map<String, SetAccumulator> setMap = new HashMap<>();
  private final Set<String> inStockCardNames = new HashSet<>();
  private final List<HitCandidate> hitCandidates = new ArrayList<>();
  private final TreeMap<YearMonth, MonthAccumulator> monthMap = new TreeMap<>();
  private final TreeMap<YearMonth, Integer> addedByMonth = new TreeMap<>();
  private final TreeMap<YearMonth, Integer> soldByMonth = new TreeMap<>();

  public ReportAccumulator(Instant generationTime) {
    this.generationDate = generationTime.atZone(AUCKLAND).toLocalDate();
  }

  public void addSku(Sku sku, List<Unit> units) {
    skuCount++;

    var price = sku.price();

    int skuInStockCount = 0;
    for (var unit : units) {
      var status = unit.status();
      if (status == UnitStatus.REMOVED) {
        continue;
      }

      var createdAt = Instant.ofEpochSecond(unit.createdAt());
      var month = YearMonth.from(createdAt.atZone(AUCKLAND));
      addedByMonth.merge(month, 1, Integer::sum);

      switch (status) {
        case IN_STOCK -> {
          inStockUnits++;
          skuInStockCount++;
          agingBandCounts[agingBandIndex(createdAt)]++;
          if (price != null) {
            inventoryValue = inventoryValue.add(price);
            priceBucketCounts[bucketIndex(price)]++;
          } else {
            unpricedUnits++;
          }
        }
        case RESERVED -> reservedUnits++;
        case SOLD -> {
          soldUnits++;
          if (unit.updatedAt() != null) {
            var soldMonth =
                YearMonth.from(Instant.ofEpochSecond(unit.updatedAt()).atZone(AUCKLAND));
            soldByMonth.merge(soldMonth, 1, Integer::sum);
          }
        }
        case REMOVED -> {}
      }
    }

    if (skuInStockCount > 0) {
      inStockCardNames.add(sku.name());
      setMap
          .computeIfAbsent(setKey(sku), k -> new SetAccumulator(sku.setCode(), sku.setName()))
          .addUnits(skuInStockCount);

      if (price != null) {
        hitCandidates.add(
            new HitCandidate(
                sku.skuId(),
                sku.name(),
                sku.setCode(),
                sku.setName(),
                sku.collectorNumber(),
                sku.finish(),
                sku.condition().name(),
                price,
                skuInStockCount));
      }
    }
  }

  public static boolean isPaidOrder(OrderState state) {
    return switch (state) {
      case TO_PICK, CONFIRMING_PULL, PICKED, FULFILLING, FULFILLED -> true;
      case RESERVING, AWAITING_PAYMENT, VOIDING, VOIDED -> false;
    };
  }

  public void addOrder(OrderSummary order) {
    if (!isPaidOrder(order.state())) {
      return;
    }
    var price =
        order.itemsTotalPrice() == null ? BigDecimal.ZERO : new BigDecimal(order.itemsTotalPrice());
    addRevenue(price);

    var month = YearMonth.from(Instant.ofEpochSecond(order.acceptedAt()).atZone(AUCKLAND));
    monthMap.computeIfAbsent(month, k -> new MonthAccumulator()).add(price);
  }

  public void addRevenue(BigDecimal price) {
    revenueToDate = revenueToDate.add(price);
  }

  public ReportPayload.Totals toTotals() {
    return new ReportPayload.Totals(
        inventoryValue.toPlainString(),
        inStockUnits,
        skuCount,
        reservedUnits,
        soldUnits,
        revenueToDate.toPlainString(),
        unpricedUnits);
  }

  public int uniqueCardNamesCount() {
    return inStockCardNames.size();
  }

  public List<ReportPayload.TopSet> toTopSets() {
    return setMap.entrySet().stream()
        .sorted(
            Comparator.<Map.Entry<String, SetAccumulator>>comparingInt(
                    e -> e.getValue().inStockUnits)
                .reversed()
                .thenComparing(e -> e.getValue().setName)
                .thenComparing(e -> e.getValue().setCode, Comparator.nullsFirst(String::compareTo)))
        .limit(TOP_SETS_LIMIT)
        .map(
            e ->
                new ReportPayload.TopSet(
                    e.getValue().setCode, e.getValue().setName, e.getValue().inStockUnits))
        .toList();
  }

  public List<ReportPayload.PriceBucket> toPriceBuckets() {
    var buckets = new ArrayList<ReportPayload.PriceBucket>(BUCKET_LABELS.length);
    for (int i = 0; i < BUCKET_LABELS.length; i++) {
      buckets.add(new ReportPayload.PriceBucket(BUCKET_LABELS[i], priceBucketCounts[i]));
    }
    return buckets;
  }

  public List<ReportPayload.AgingBand> toAgingBands() {
    var bands = new ArrayList<ReportPayload.AgingBand>(AGING_LABELS.length);
    for (int i = 0; i < AGING_LABELS.length; i++) {
      bands.add(new ReportPayload.AgingBand(AGING_LABELS[i], agingBandCounts[i]));
    }
    return bands;
  }

  public List<ReportPayload.TopHit> toTopHits() {
    return hitCandidates.stream()
        .sorted(
            Comparator.<HitCandidate, BigDecimal>comparing(HitCandidate::price)
                .reversed()
                .thenComparing(HitCandidate::name))
        .limit(TOP_HITS_LIMIT)
        .map(
            h ->
                new ReportPayload.TopHit(
                    h.skuId(),
                    h.name(),
                    h.setCode(),
                    h.setName(),
                    h.collectorNumber(),
                    h.finish(),
                    h.condition(),
                    h.price().toPlainString(),
                    h.inStockUnits()))
        .toList();
  }

  public List<ReportPayload.RevenueByMonth> toRevenueByMonth() {
    if (monthMap.isEmpty()) {
      return List.of();
    }

    var revenueByMonth = new ArrayList<ReportPayload.RevenueByMonth>();
    var month = trendStartMonth(monthMap.firstKey());
    var lastMonth = YearMonth.from(generationDate);
    while (!month.isAfter(lastMonth)) {
      var accumulator = monthMap.get(month);
      revenueByMonth.add(
          new ReportPayload.RevenueByMonth(
              month.toString(),
              accumulator == null ? "0" : accumulator.revenue.toPlainString(),
              accumulator == null ? 0 : accumulator.orderCount));
      month = month.plusMonths(1);
    }
    return revenueByMonth;
  }

  public List<ReportPayload.IntakeVsSalesByMonth> toIntakeVsSalesByMonth() {
    var allMonths = new TreeSet<YearMonth>();
    allMonths.addAll(addedByMonth.keySet());
    allMonths.addAll(soldByMonth.keySet());
    if (allMonths.isEmpty()) {
      return List.of();
    }

    var intakeVsSalesByMonth = new ArrayList<ReportPayload.IntakeVsSalesByMonth>();
    var month = trendStartMonth(allMonths.first());
    var lastMonth = YearMonth.from(generationDate);
    while (!month.isAfter(lastMonth)) {
      intakeVsSalesByMonth.add(
          new ReportPayload.IntakeVsSalesByMonth(
              month.toString(),
              addedByMonth.getOrDefault(month, 0),
              soldByMonth.getOrDefault(month, 0)));
      month = month.plusMonths(1);
    }
    return intakeVsSalesByMonth;
  }

  private YearMonth trendStartMonth(YearMonth firstMonth) {
    var earliestMonth = YearMonth.from(generationDate).minusMonths(TREND_MONTHS_LIMIT - 1);
    return firstMonth.isBefore(earliestMonth) ? earliestMonth : firstMonth;
  }

  private static String setKey(Sku sku) {
    return sku.setCode() == null ? "name#" + sku.setName() : "code#" + sku.setCode();
  }

  private static int bucketIndex(BigDecimal price) {
    if (price.compareTo(BUCKET_0_50) < 0) {
      return 0;
    } else if (price.compareTo(BUCKET_1) < 0) {
      return 1;
    } else if (price.compareTo(BUCKET_2) < 0) {
      return 2;
    } else if (price.compareTo(BUCKET_5) < 0) {
      return 3;
    } else if (price.compareTo(BUCKET_10) < 0) {
      return 4;
    } else {
      return 5;
    }
  }

  private int agingBandIndex(Instant createdAt) {
    var unitDate = createdAt.atZone(AUCKLAND).toLocalDate();
    var days = ChronoUnit.DAYS.between(unitDate, generationDate);
    if (days <= 30) {
      return 0;
    } else if (days <= 90) {
      return 1;
    } else if (days <= 180) {
      return 2;
    } else {
      return 3;
    }
  }

  private static class SetAccumulator {
    final String setCode;
    final String setName;
    int inStockUnits;

    SetAccumulator(String setCode, String setName) {
      this.setCode = setCode;
      this.setName = setName;
    }

    void addUnits(int count) {
      inStockUnits += count;
    }
  }

  private record HitCandidate(
      String skuId,
      String name,
      String setCode,
      String setName,
      String collectorNumber,
      String finish,
      String condition,
      BigDecimal price,
      int inStockUnits) {}

  private static class MonthAccumulator {
    BigDecimal revenue = BigDecimal.ZERO;
    int orderCount = 0;

    void add(BigDecimal price) {
      revenue = revenue.add(price);
      orderCount++;
    }
  }
}
