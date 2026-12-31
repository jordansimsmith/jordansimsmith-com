package com.jordansimsmith.tcgaccounting.accounts.server;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.KeysAndAttributes;

@NullMarked
public class TransactionsRepository {
  private final DynamoDbClient client;
  private final DynamoDbTable<TransactionItem> transactionTable;

  public TransactionsRepository(
      DynamoDbClient client, DynamoDbTable<TransactionItem> transactionTable) {
    this.client = client;
    this.transactionTable = transactionTable;
  }

  public List<TransactionItem> findTransactions(String user, List<String> transactionIds) {
    var keys =
        transactionIds.stream()
            .distinct()
            .map(id -> key(TransactionItem.formatPk(user), TransactionItem.formatSk(id)))
            .toList();
    return findItems(transactionTable.tableName(), keys).stream()
        .map(transactionTable.tableSchema()::mapToItem)
        .toList();
  }

  private List<Map<String, AttributeValue>> findItems(
      String tableName, List<Map<String, AttributeValue>> keys) {
    if (keys.isEmpty()) {
      return List.of();
    }
    var response =
        client.batchGetItem(
            b ->
                b.requestItems(
                    Map.of(
                        tableName,
                        KeysAndAttributes.builder().keys(keys).consistentRead(true).build())));
    if (!response.unprocessedKeys().isEmpty()) {
      throw new IllegalStateException("transaction read incomplete");
    }
    return Objects.requireNonNull(response.responses().get(tableName));
  }

  private Map<String, AttributeValue> key(String partition, String sortKey) {
    return Map.of("pk", AttributeValue.fromS(partition), "sk", AttributeValue.fromS(sortKey));
  }
}
