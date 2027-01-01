package com.jordansimsmith.tcginventory.inventory.server;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.Page;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@NullMarked
public class InventoryReadRepository {
  private final DynamoDbTable<InventorySkuItem> skuTable;
  private final DynamoDbTable<InventoryUnitItem> unitTable;

  public InventoryReadRepository(
      DynamoDbTable<InventorySkuItem> skuTable, DynamoDbTable<InventoryUnitItem> unitTable) {
    this.skuTable = skuTable;
    this.unitTable = unitTable;
  }

  @Nullable
  public Page<InventorySkuItem> findSkus(
      String user,
      @Nullable String game,
      String search,
      int limit,
      @Nullable Map<String, AttributeValue> continuation) {
    var request =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(InventorySkuItem.formatGsi2pk(user))
                        .sortValue(InventorySkuItem.formatGsi2skPrefix(game, search))
                        .build()))
            .scanIndexForward(true)
            .limit(limit)
            .exclusiveStartKey(continuation)
            .build();
    return skuTable.index("gsi2").query(request).stream().findFirst().orElse(null);
  }

  @Nullable
  public Page<InventorySkuItem> findDirtySkus(
      String user, boolean dirty, int limit, @Nullable Map<String, AttributeValue> continuation) {
    var request =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(InventorySkuItem.formatGsi1pk(user, dirty))
                        .sortValue(InventorySkuItem.formatGsi1skPrefix())
                        .build()))
            .scanIndexForward(true)
            .limit(limit)
            .exclusiveStartKey(continuation)
            .build();
    return skuTable.index("gsi1").query(request).stream().findFirst().orElse(null);
  }

  @Nullable
  public InventorySkuItem getSku(String user, String skuId) {
    var key =
        Key.builder()
            .partitionValue(InventorySkuItem.formatPk(user, skuId))
            .sortValue("SKU")
            .build();
    return skuTable.getItem(request -> request.key(key).consistentRead(true));
  }

  @Nullable
  public InventoryUnitItem getUnit(String user, String skuId, int sequenceNumber) {
    var key =
        Key.builder()
            .partitionValue(InventoryUnitItem.formatPk(user, skuId))
            .sortValue(InventoryUnitItem.formatSk(sequenceNumber))
            .build();
    return unitTable.getItem(request -> request.key(key).consistentRead(true));
  }

  @Nullable
  public InventorySkuItem getSkuForUnit(InventoryUnitItem unit) {
    return skuTable.getItem(
        request ->
            request
                .key(Key.builder().partitionValue(unit.getPk()).sortValue("SKU").build())
                .consistentRead(true));
  }

  public List<InventoryUnitItem> findBlockUnits(String user, String game, int blockNumber) {
    var firstSequence = (long) blockNumber * 100;
    var lastSequence = firstSequence + 99;
    var request =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBetween(
                    Key.builder()
                        .partitionValue(InventoryUnitItem.formatGsi3pk(user, game))
                        .sortValue(firstSequence)
                        .build(),
                    Key.builder()
                        .partitionValue(InventoryUnitItem.formatGsi3pk(user, game))
                        .sortValue(lastSequence)
                        .build()))
            .scanIndexForward(true)
            .build();
    return unitTable.index(InventoryUnitItem.GSI3_NAME).query(request).stream()
        .flatMap(page -> page.items().stream())
        .toList();
  }

  public @Nullable Page<InventoryUnitItem> findUnits(
      String user, String skuId, int limit, @Nullable Map<String, AttributeValue> continuation) {
    var request =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(InventoryUnitItem.formatPk(user, skuId))
                        .sortValue(InventoryUnitItem.UNIT_PREFIX)
                        .build()))
            .consistentRead(true)
            .scanIndexForward(true)
            .limit(limit)
            .exclusiveStartKey(continuation)
            .build();
    return unitTable.query(request).stream().findFirst().orElse(null);
  }
}
