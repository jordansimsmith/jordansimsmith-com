package com.jordansimsmith.tcgaccounting.accounts.server;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class FinancialYearItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String FINANCIAL_YEAR = "financial_year";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable Integer financialYear;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return Objects.requireNonNull(pk);
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return Objects.requireNonNull(sk);
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute(USER)
  public String getUser() {
    return Objects.requireNonNull(user);
  }

  public void setUser(String user) {
    this.user = user;
  }

  @DynamoDbAttribute(FINANCIAL_YEAR)
  public Integer getFinancialYear() {
    return Objects.requireNonNull(financialYear);
  }

  public void setFinancialYear(Integer financialYear) {
    this.financialYear = financialYear;
  }

  public static String formatPk(String user) {
    return "USER#" + user + "#ACCOUNTS";
  }

  public static String formatSk(int financialYear) {
    return "YEAR#" + financialYear;
  }

  public static FinancialYearItem create(String user, int financialYear) {
    var item = new FinancialYearItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(financialYear));
    item.setUser(user);
    item.setFinancialYear(financialYear);
    return item;
  }
}
