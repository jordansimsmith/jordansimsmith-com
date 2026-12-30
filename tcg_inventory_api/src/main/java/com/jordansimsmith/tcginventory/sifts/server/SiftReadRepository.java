package com.jordansimsmith.tcginventory.sifts.server;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class SiftReadRepository {
  private final DynamoDbTable<SiftItem> siftTable;
  private final DynamoDbTable<SiftRowItem> siftRowTable;
  private final DynamoDbTable<CreateSiftOperationItem> createSiftOperationTable;

  public SiftReadRepository(
      DynamoDbTable<SiftItem> siftTable,
      DynamoDbTable<SiftRowItem> siftRowTable,
      DynamoDbTable<CreateSiftOperationItem> createSiftOperationTable) {
    this.siftTable = siftTable;
    this.siftRowTable = siftRowTable;
    this.createSiftOperationTable = createSiftOperationTable;
  }

  @Nullable
  public SiftItem getSift(String user, String siftId) {
    var key =
        Key.builder()
            .partitionValue(SiftItem.formatPk(user))
            .sortValue(SiftItem.formatSk(siftId))
            .build();
    return siftTable.getItem(request -> request.key(key).consistentRead(true));
  }

  @Nullable
  public CreateSiftOperationItem getCreateSiftOperation(String user, String operationId) {
    var key =
        Key.builder()
            .partitionValue(CreateSiftOperationItem.formatPk(user))
            .sortValue(CreateSiftOperationItem.formatSk(operationId))
            .build();
    return createSiftOperationTable.getItem(request -> request.key(key).consistentRead(true));
  }

  public List<SiftRowItem> findRows(String user, String siftId) {
    var request =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(SiftRowItem.formatPk(user, siftId))
                        .sortValue(SiftRowItem.ROW_PREFIX)
                        .build()))
            .scanIndexForward(true)
            .consistentRead(true)
            .build();
    return siftRowTable.query(request).stream().flatMap(page -> page.items().stream()).toList();
  }

  public SiftPage findSifts(
      String user, int limit, @Nullable Map<String, AttributeValue> exclusiveStartKey) {
    var requestBuilder =
        QueryEnhancedRequest.builder()
            .queryConditional(
                QueryConditional.sortBeginsWith(
                    Key.builder()
                        .partitionValue(SiftItem.formatPk(user))
                        .sortValue(SiftItem.SIFT_PREFIX)
                        .build()))
            .scanIndexForward(false)
            .consistentRead(false)
            .limit(limit);
    if (exclusiveStartKey != null) {
      requestBuilder.exclusiveStartKey(exclusiveStartKey);
    }

    var page = siftTable.query(requestBuilder.build()).stream().findFirst().orElse(null);
    if (page == null) {
      return new SiftPage(List.of(), null);
    }
    return new SiftPage(page.items(), page.lastEvaluatedKey());
  }

  public record SiftPage(
      List<SiftItem> items, @Nullable Map<String, AttributeValue> lastEvaluatedKey) {}
}
