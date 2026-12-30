package com.jordansimsmith.tcginventory.orders.server;

import com.jordansimsmith.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.Update;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

public class OrderMutationRepository {
  private final DynamoDbTable<OrderItem> orderTable;
  private final DynamoDbTable<OrderRowItem> rowTable;
  private final DynamoDbClient dynamoDbClient;
  private final String tableName;
  private final Clock clock;

  public OrderMutationRepository(
      DynamoDbTable<OrderItem> orderTable,
      DynamoDbTable<OrderRowItem> rowTable,
      DynamoDbClient dynamoDbClient,
      String tableName,
      Clock clock) {
    this.orderTable = orderTable;
    this.rowTable = rowTable;
    this.dynamoDbClient = dynamoDbClient;
    this.tableName = tableName;
    this.clock = clock;
  }

  public void createReservingOrder(OrderItem order, List<OrderRowItem> rows) {
    for (var row : rows) {
      rowTable.putItem(row);
    }
    dynamoDbClient.putItem(
        PutItemRequest.builder()
            .tableName(tableName)
            .item(orderTable.tableSchema().itemToMap(order, true))
            .conditionExpression("attribute_not_exists(pk)")
            .build());
  }

  public void recordReservation(
      String user, String orderId, int position, int unitIndex, int sequenceNumber) {
    var now = AttributeValue.fromN(Long.toString(clock.now().getEpochSecond()));
    dynamoDbClient.transactWriteItems(
        TransactWriteItemsRequest.builder()
            .transactItems(
                TransactWriteItem.builder()
                    .update(
                        Update.builder()
                            .tableName(tableName)
                            .key(orderKey(user, orderId))
                            .updateExpression("SET updated_at = :now")
                            .conditionExpression("#status = :reserving")
                            .expressionAttributeNames(Map.of("#status", "status"))
                            .expressionAttributeValues(
                                Map.of(
                                    ":now", now, ":reserving", AttributeValue.fromS("reserving")))
                            .build())
                    .build(),
                TransactWriteItem.builder()
                    .update(
                        Update.builder()
                            .tableName(tableName)
                            .key(rowKey(user, orderId, position))
                            .updateExpression(
                                "SET allocated_sequence_numbers[" + unitIndex + "] = :sequence")
                            .conditionExpression(
                                "attribute_exists(pk) AND size(allocated_sequence_numbers) ="
                                    + " :unitIndex")
                            .expressionAttributeValues(
                                Map.of(
                                    ":sequence",
                                        AttributeValue.fromN(Integer.toString(sequenceNumber)),
                                    ":unitIndex",
                                        AttributeValue.fromN(Integer.toString(unitIndex))))
                            .build())
                    .build())
            .build());
  }

  public void advanceOrderToAwaitingPayment(String user, String orderId) {
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression("SET #status = :awaitingPayment, updated_at = :now")
            .conditionExpression("#status = :reserving")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(
                Map.of(
                    ":awaitingPayment", AttributeValue.fromS("awaiting_payment"),
                    ":reserving", AttributeValue.fromS("reserving"),
                    ":now", now()))
            .build());
  }

  public void advanceOrderToPickReady(
      String user,
      String orderId,
      @Nullable String fetchtcgStatus,
      @Nullable String deliveryInstructions,
      @Nullable String postageOption) {
    var values =
        new HashMap<>(
            Map.of(
                ":toPick", AttributeValue.fromS("to_pick"),
                ":awaitingPayment", AttributeValue.fromS("awaiting_payment"),
                ":fetchtcgStatus", stringValue(fetchtcgStatus),
                ":confirmedPaymentReceived", AttributeValue.fromBool(true),
                ":postageOption", stringValue(postageOption),
                ":now", now()));
    var update =
        "SET #status = :toPick, fetchtcg_status = :fetchtcgStatus, "
            + "fetchtcg_confirmed_payment_received = :confirmedPaymentReceived, "
            + "postage_option = :postageOption, updated_at = :now";
    if (deliveryInstructions != null) {
      update += ", delivery_instructions = :deliveryInstructions";
      values.put(":deliveryInstructions", AttributeValue.fromS(deliveryInstructions));
    }
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression(update)
            .conditionExpression("#status = :awaitingPayment")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(values)
            .build());
  }

  public void startVoiding(String user, OrderItem order, String cancelledStatus) {
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, order.getOrderId()))
            .updateExpression(
                "SET #status = :voiding, fetchtcg_status = :external, updated_at = :now")
            .conditionExpression("#status = :awaiting")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(
                Map.of(
                    ":voiding", AttributeValue.fromS("voiding"),
                    ":awaiting", AttributeValue.fromS("awaiting_payment"),
                    ":external", AttributeValue.fromS(cancelledStatus),
                    ":now", now()))
            .build());
  }

  public void finishVoiding(String user, String orderId) {
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression(
                "SET #status = :voided, updated_at = :now REMOVE"
                    + " fetchtcg_confirmed_payment_received")
            .conditionExpression("#status = :voiding")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(
                Map.of(
                    ":voided", AttributeValue.fromS("voided"),
                    ":voiding", AttributeValue.fromS("voiding"),
                    ":now", now()))
            .build());
  }

  public void startConfirmingPull(String user, String orderId) {
    var now = now();
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression("SET #status = :confirmingPull, updated_at = :now")
            .conditionExpression("#status = :toPick")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(
                Map.of(
                    ":confirmingPull", AttributeValue.fromS("confirming_pull"),
                    ":toPick", AttributeValue.fromS("to_pick"),
                    ":now", now))
            .build());
  }

  public void finishConfirmingPull(String user, String orderId) {
    var now = now();
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression("SET #status = :picked, updated_at = :now")
            .conditionExpression("#status = :confirmingPull")
            .expressionAttributeNames(Map.of("#status", "status"))
            .expressionAttributeValues(
                Map.of(
                    ":picked", AttributeValue.fromS("picked"),
                    ":confirmingPull", AttributeValue.fromS("confirming_pull"),
                    ":now", now))
            .build());
  }

  public void startFulfilling(String user, String orderId, @Nullable String trackingNumber) {
    var updateExpression = "SET #status = :fulfilling, updated_at = :now";
    var values = new HashMap<String, AttributeValue>();
    values.put(":picked", AttributeValue.fromS("picked"));
    values.put(":fulfilling", AttributeValue.fromS("fulfilling"));
    values.put(":now", now());
    if (trackingNumber != null) {
      updateExpression += ", tracking_number = :trackingNumber";
      values.put(":trackingNumber", AttributeValue.fromS(trackingNumber));
    }
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression(updateExpression)
            .conditionExpression("#status = :picked")
            .expressionAttributeNames(Map.of("#status", OrderItem.STATUS))
            .expressionAttributeValues(values)
            .build());
  }

  public void finishFulfilling(String user, String orderId) {
    dynamoDbClient.updateItem(
        UpdateItemRequest.builder()
            .tableName(tableName)
            .key(orderKey(user, orderId))
            .updateExpression("SET #status = :fulfilled, updated_at = :now")
            .conditionExpression("#status = :fulfilling")
            .expressionAttributeNames(Map.of("#status", OrderItem.STATUS))
            .expressionAttributeValues(
                Map.of(
                    ":fulfilled", AttributeValue.fromS("fulfilled"),
                    ":fulfilling", AttributeValue.fromS("fulfilling"),
                    ":now", now()))
            .build());
  }

  private Map<String, AttributeValue> orderKey(String user, String orderId) {
    return Map.of(
        OrderItem.PK, AttributeValue.fromS(OrderItem.formatPk(user)),
        OrderItem.SK, AttributeValue.fromS(OrderItem.formatSk(orderId)));
  }

  private Map<String, AttributeValue> rowKey(String user, String orderId, int position) {
    return Map.of(
        OrderRowItem.PK, AttributeValue.fromS(OrderRowItem.formatPk(user, orderId)),
        OrderRowItem.SK, AttributeValue.fromS(OrderRowItem.formatSk(position)));
  }

  private AttributeValue now() {
    return AttributeValue.fromN(Long.toString(clock.now().getEpochSecond()));
  }

  private static AttributeValue stringValue(@Nullable String value) {
    return value == null ? AttributeValue.fromNul(true) : AttributeValue.fromS(value);
  }
}
