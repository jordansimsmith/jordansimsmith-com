package com.jordansimsmith.tcginventory.sifts.server;

import java.util.List;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;

public class SiftMutationRepository {
  private final DynamoDbClient dynamoDbClient;
  private final String tableName;

  public SiftMutationRepository(DynamoDbClient dynamoDbClient, String tableName) {
    this.dynamoDbClient = dynamoDbClient;
    this.tableName = tableName;
  }

  public void createRows(List<SiftRowItem> rows) {
    var schema = TableSchema.fromBean(SiftRowItem.class);
    for (var row : rows) {
      dynamoDbClient.putItem(
          request -> request.tableName(tableName).item(schema.itemToMap(row, true)));
    }
  }

  public void createSift(SiftItem item, CreateSiftOperationItem operation) {
    dynamoDbClient.transactWriteItems(
        TransactWriteItemsRequest.builder()
            .transactItems(
                TransactWriteItem.builder()
                    .put(
                        Put.builder()
                            .tableName(tableName)
                            .item(TableSchema.fromBean(SiftItem.class).itemToMap(item, true))
                            .conditionExpression("attribute_not_exists(pk)")
                            .build())
                    .build(),
                TransactWriteItem.builder()
                    .put(
                        Put.builder()
                            .tableName(tableName)
                            .item(
                                TableSchema.fromBean(CreateSiftOperationItem.class)
                                    .itemToMap(operation, true))
                            .conditionExpression("attribute_not_exists(pk)")
                            .build())
                    .build())
            .build());
  }
}
