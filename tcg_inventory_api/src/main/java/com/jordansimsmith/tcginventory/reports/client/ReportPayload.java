package com.jordansimsmith.tcginventory.reports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ReportPayload(
    @JsonProperty("totals") Totals totals,
    @JsonProperty("revenue_by_month") List<RevenueByMonth> revenueByMonth,
    @JsonProperty("intake_vs_sales_by_month") List<IntakeVsSalesByMonth> intakeVsSalesByMonth,
    @JsonProperty("sell_through_month") String sellThroughMonth,
    @JsonProperty("games") List<GameReport> games) {

  public record GameReport(
      @JsonProperty("game") String game,
      @JsonProperty("unique_card_names") int uniqueCardNames,
      @JsonProperty("totals") Totals totals,
      @JsonProperty("top_hits") List<TopHit> topHits,
      @JsonProperty("top_sets") List<TopSet> topSets,
      @JsonProperty("aging_bands") List<AgingBand> agingBands,
      @JsonProperty("price_buckets") List<PriceBucket> priceBuckets) {}

  public record Totals(
      @JsonProperty("inventory_value") String inventoryValue,
      @JsonProperty("in_stock_units") int inStockUnits,
      @JsonProperty("sku_count") int skuCount,
      @JsonProperty("reserved_units") int reservedUnits,
      @JsonProperty("sold_units") int soldUnits,
      @JsonProperty("revenue_to_date") String revenueToDate,
      @JsonProperty("unpriced_units") int unpricedUnits) {}

  public record TopSet(
      @JsonProperty("set_code") @Nullable String setCode,
      @JsonProperty("set_name") String setName,
      @JsonProperty("in_stock_units") int inStockUnits) {}

  public record PriceBucket(
      @JsonProperty("label") String label,
      @JsonProperty("in_stock_units") int inStockUnits,
      @JsonProperty("sold_units") int soldUnits,
      @JsonProperty("sell_through_percentage") @Nullable String sellThroughPercentage) {}

  public record TopHit(
      @JsonProperty("sku_id") String skuId,
      @JsonProperty("name") String name,
      @JsonProperty("set_code") @Nullable String setCode,
      @JsonProperty("set_name") @Nullable String setName,
      @JsonProperty("collector_number") String collectorNumber,
      @JsonProperty("finish") String finish,
      @JsonProperty("condition") String condition,
      @JsonProperty("price") String price,
      @JsonProperty("in_stock_units") int inStockUnits) {}

  public record AgingBand(
      @JsonProperty("label") String label, @JsonProperty("in_stock_units") int inStockUnits) {}

  public record RevenueByMonth(
      @JsonProperty("month") String month,
      @JsonProperty("revenue") String revenue,
      @JsonProperty("order_count") int orderCount) {}

  public record IntakeVsSalesByMonth(
      @JsonProperty("month") String month,
      @JsonProperty("added_units") int addedUnits,
      @JsonProperty("sold_units") int soldUnits) {}
}
