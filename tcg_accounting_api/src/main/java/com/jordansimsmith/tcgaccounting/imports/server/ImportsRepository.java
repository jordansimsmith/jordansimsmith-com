package com.jordansimsmith.tcgaccounting.imports.server;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;

@NullMarked
public class ImportsRepository {
  public record Page<T>(List<T> items, @Nullable Map<String, AttributeValue> lastEvaluatedKey) {}

  private final DynamoDbClient client;
  private final DynamoDbTable<ImportItem> importTable;
  private final DynamoDbTable<ImportRowItem> rowTable;
  private final DynamoDbTable<ImportSettingsItem> settingsTable;

  public ImportsRepository(
      DynamoDbClient client,
      DynamoDbTable<ImportItem> importTable,
      DynamoDbTable<ImportRowItem> rowTable,
      DynamoDbTable<ImportSettingsItem> settingsTable) {
    this.client = client;
    this.importTable = importTable;
    this.rowTable = rowTable;
    this.settingsTable = settingsTable;
  }

  @Nullable
  public ImportSettingsItem getSettings(String user) {
    var key =
        Key.builder()
            .partitionValue(ImportSettingsItem.formatPk(user))
            .sortValue(ImportSettingsItem.formatSk())
            .build();
    return settingsTable.getItem(b -> b.key(key).consistentRead(true));
  }

  @Nullable
  public ImportItem getImport(String user, String importId) {
    var key =
        Key.builder()
            .partitionValue(ImportItem.formatPk(user))
            .sortValue(ImportItem.formatSk(importId))
            .build();
    return importTable.getItem(b -> b.key(key).consistentRead(true));
  }

  public void create(ImportItem item, ImportSettingsItem settings) {
    client.transactWriteItems(
        b ->
            b.transactItems(
                TransactWriteItem.builder()
                    .put(
                        p ->
                            p.tableName(importTable.tableName())
                                .item(importTable.tableSchema().itemToMap(item, true))
                                .conditionExpression("attribute_not_exists(pk)"))
                    .build(),
                TransactWriteItem.builder()
                    .update(
                        u ->
                            u.tableName(settingsTable.tableName())
                                .key(key(settings.getPk(), settings.getSk()))
                                .updateExpression("SET active_import_id = :id, #user = :user")
                                .conditionExpression(
                                    "attribute_exists(cutoff_transaction_id) AND"
                                        + " attribute_not_exists(active_import_id)")
                                .expressionAttributeNames(Map.of("#user", "user"))
                                .expressionAttributeValues(
                                    Map.of(
                                        ":id",
                                        AttributeValue.fromS(
                                            Objects.requireNonNull(settings.getActiveImportId())),
                                        ":user",
                                        AttributeValue.fromS(settings.getUser()))))
                    .build()));
  }

  public void updateStatus(ImportItem item, String expectedStatus) {
    client.updateItem(
        b ->
            b.tableName(importTable.tableName())
                .key(key(item.getPk(), item.getSk()))
                .updateExpression("SET #status = :status, updated_at = :now")
                .conditionExpression("#status = :expected")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(
                    Map.of(
                        ":status",
                        AttributeValue.fromS(item.getStatus()),
                        ":expected",
                        AttributeValue.fromS(expectedStatus),
                        ":now",
                        AttributeValue.fromN(item.getUpdatedAt().toString()))));
  }

  public void bindBankAccount(ImportSettingsItem item) {
    client.updateItem(
        b ->
            b.tableName(settingsTable.tableName())
                .key(key(item.getPk(), item.getSk()))
                .updateExpression("SET bank_account = :account, #user = :user")
                .conditionExpression(
                    "attribute_not_exists(bank_account) OR bank_account = :account")
                .expressionAttributeNames(Map.of("#user", "user"))
                .expressionAttributeValues(
                    Map.of(
                        ":account",
                        AttributeValue.fromS(Objects.requireNonNull(item.getBankAccount())),
                        ":user",
                        AttributeValue.fromS(item.getUser()))));
  }

  public void create(ImportRowItem row) {
    rowTable.putItem(row);
  }

  public void update(ImportItem metadata, int expectedWrittenRowCount) {
    client.putItem(
        b ->
            b.tableName(importTable.tableName())
                .item(importTable.tableSchema().itemToMap(metadata, true))
                .conditionExpression("#status = :processing AND written_row_count = :expected")
                .expressionAttributeNames(Map.of("#status", "status"))
                .expressionAttributeValues(
                    Map.of(
                        ":processing", AttributeValue.fromS("processing"),
                        ":expected",
                            AttributeValue.fromN(Integer.toString(expectedWrittenRowCount)))));
  }

  public Page<ImportItem> findImports(
      String user, int limit, @Nullable Map<String, AttributeValue> exclusiveStartKey) {
    var builder =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(ImportItem.formatPk(user))
                        .sortValue("IMPORT#")
                        .build()))
            .limit(limit)
            .scanIndexForward(false)
            .consistentRead(true);
    if (exclusiveStartKey != null) {
      builder.exclusiveStartKey(exclusiveStartKey);
    }
    var page = importTable.query(builder.build()).stream().findFirst().orElseThrow();
    return new Page<>(page.items(), page.lastEvaluatedKey());
  }

  public Page<ImportRowItem> findImportRows(
      String user,
      String importId,
      int limit,
      @Nullable Map<String, AttributeValue> exclusiveStartKey) {
    var builder =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(ImportRowItem.formatPk(user, importId))
                        .sortValue("ROW#")
                        .build()))
            .limit(limit)
            .scanIndexForward(false)
            .consistentRead(true);
    if (exclusiveStartKey != null) {
      builder.exclusiveStartKey(exclusiveStartKey);
    }
    var page = rowTable.query(builder.build()).stream().findFirst().orElseThrow();
    return new Page<>(page.items(), page.lastEvaluatedKey());
  }

  private Map<String, AttributeValue> key(String partition, String sortKey) {
    return Map.of("pk", AttributeValue.fromS(partition), "sk", AttributeValue.fromS(sortKey));
  }
}
