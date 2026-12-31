package com.jordansimsmith.tcginventory.catalog.server;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

@NullMarked
public class CatalogRepository {
  private final DynamoDbTable<CatalogSnapshotItem> catalogSnapshotTable;
  private final DynamoDbClient dynamoDbClient;

  public CatalogRepository(
      DynamoDbTable<CatalogSnapshotItem> catalogSnapshotTable, DynamoDbClient dynamoDbClient) {
    this.catalogSnapshotTable = catalogSnapshotTable;
    this.dynamoDbClient = dynamoDbClient;
  }

  @Nullable
  public CatalogSnapshotItem getSnapshot(String game, String snapshotId, int schemaVersion) {
    return catalogSnapshotTable.getItem(
        request ->
            request
                .key(
                    Key.builder()
                        .partitionValue(CatalogSnapshotItem.formatPk(game, schemaVersion))
                        .sortValue(CatalogSnapshotItem.formatSk(snapshotId))
                        .build())
                .consistentRead(true));
  }

  @Nullable
  public CatalogSnapshotItem getLatestSnapshot(String game, int schemaVersion) {
    return catalogSnapshotTable
        .query(
            QueryEnhancedRequest.builder()
                .queryConditional(
                    QueryConditional.sortBeginsWith(
                        Key.builder()
                            .partitionValue(CatalogSnapshotItem.formatPk(game, schemaVersion))
                            .sortValue(CatalogSnapshotItem.SNAPSHOT_PREFIX)
                            .build()))
                .scanIndexForward(false)
                .limit(1)
                .consistentRead(true)
                .build())
        .stream()
        .findFirst()
        .flatMap(page -> page.items().stream().findFirst())
        .orElse(null);
  }

  public CatalogSnapshotItem createSnapshot(CatalogSnapshotItem item) {
    dynamoDbClient.putItem(
        PutItemRequest.builder()
            .tableName(catalogSnapshotTable.tableName())
            .item(catalogSnapshotTable.tableSchema().itemToMap(item, true))
            .conditionExpression("attribute_not_exists(" + CatalogSnapshotItem.PK + ")")
            .build());
    return item;
  }
}
