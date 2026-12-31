package com.jordansimsmith.tcgaccounting.accounts.server;

import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

@NullMarked
public class AccountsRepository {
  private final DynamoDbTable<FinancialYearItem> table;

  public AccountsRepository(DynamoDbTable<FinancialYearItem> table) {
    this.table = table;
  }

  public List<FinancialYearItem> findFinancialYears(String user) {
    var key =
        Key.builder().partitionValue(FinancialYearItem.formatPk(user)).sortValue("YEAR#").build();
    return table
        .query(
            request ->
                request
                    .queryConditional(QueryConditional.sortBeginsWith(key))
                    .consistentRead(true)
                    .scanIndexForward(false))
        .items()
        .stream()
        .toList();
  }

  @Nullable
  public FinancialYearItem getFinancialYear(String user, int year) {
    var key =
        Key.builder()
            .partitionValue(FinancialYearItem.formatPk(user))
            .sortValue(FinancialYearItem.formatSk(year))
            .build();
    return table.getItem(request -> request.key(key).consistentRead(true));
  }
}
