package com.jordansimsmith.tcgaccounting.imports.server;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class ImportRowItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String IMPORT_ID = "import_id";
  public static final String ROW_ID = "row_id";
  public static final String SOURCE_ROW_NUMBER = "source_row_number";
  public static final String BANK_TRANSACTION_ID = "bank_transaction_id";
  public static final String DATE = "date";
  public static final String FINANCIAL_YEAR = "financial_year";
  public static final String TRANSACTION_TYPE = "transaction_type";
  public static final String CHEQUE_NUMBER = "cheque_number";
  public static final String PAYEE = "payee";
  public static final String MEMO = "memo";
  public static final String AMOUNT = "amount";
  public static final String CATEGORY = "category";
  public static final String VERSION = "version";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String importId;
  private @Nullable String rowId;
  private @Nullable Integer sourceRowNumber;
  private @Nullable String bankTransactionId;
  private @Nullable String date;
  private @Nullable Integer financialYear;
  private @Nullable String transactionType;
  private @Nullable String chequeNumber;
  private @Nullable String payee;
  private @Nullable String memo;
  private @Nullable String amount;
  private @Nullable String category;
  private @Nullable Integer version;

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

  @DynamoDbAttribute(IMPORT_ID)
  public String getImportId() {
    return Objects.requireNonNull(importId);
  }

  public void setImportId(String importId) {
    this.importId = importId;
  }

  @DynamoDbAttribute(ROW_ID)
  public String getRowId() {
    return Objects.requireNonNull(rowId);
  }

  public void setRowId(String rowId) {
    this.rowId = rowId;
  }

  @DynamoDbAttribute(SOURCE_ROW_NUMBER)
  public Integer getSourceRowNumber() {
    return Objects.requireNonNull(sourceRowNumber);
  }

  public void setSourceRowNumber(Integer sourceRowNumber) {
    this.sourceRowNumber = sourceRowNumber;
  }

  @DynamoDbAttribute(BANK_TRANSACTION_ID)
  public String getBankTransactionId() {
    return Objects.requireNonNull(bankTransactionId);
  }

  public void setBankTransactionId(String bankTransactionId) {
    this.bankTransactionId = bankTransactionId;
  }

  @DynamoDbAttribute(DATE)
  public String getDate() {
    return Objects.requireNonNull(date);
  }

  public void setDate(String date) {
    this.date = date;
  }

  @DynamoDbAttribute(FINANCIAL_YEAR)
  public Integer getFinancialYear() {
    return Objects.requireNonNull(financialYear);
  }

  public void setFinancialYear(Integer financialYear) {
    this.financialYear = financialYear;
  }

  @DynamoDbAttribute(TRANSACTION_TYPE)
  public String getTransactionType() {
    return Objects.requireNonNull(transactionType);
  }

  public void setTransactionType(String transactionType) {
    this.transactionType = transactionType;
  }

  @DynamoDbAttribute(CHEQUE_NUMBER)
  public String getChequeNumber() {
    return Objects.requireNonNull(chequeNumber);
  }

  public void setChequeNumber(String chequeNumber) {
    this.chequeNumber = chequeNumber;
  }

  @DynamoDbAttribute(PAYEE)
  public String getPayee() {
    return Objects.requireNonNull(payee);
  }

  public void setPayee(String payee) {
    this.payee = payee;
  }

  @DynamoDbAttribute(MEMO)
  public String getMemo() {
    return Objects.requireNonNull(memo);
  }

  public void setMemo(String memo) {
    this.memo = memo;
  }

  @DynamoDbAttribute(AMOUNT)
  public String getAmount() {
    return Objects.requireNonNull(amount);
  }

  public void setAmount(String amount) {
    this.amount = amount;
  }

  @DynamoDbAttribute(CATEGORY)
  public String getCategory() {
    return Objects.requireNonNull(category);
  }

  public void setCategory(String category) {
    this.category = category;
  }

  @DynamoDbAttribute(VERSION)
  public Integer getVersion() {
    return Objects.requireNonNull(version);
  }

  public void setVersion(Integer version) {
    this.version = version;
  }

  public static String formatPk(String user, String importId) {
    return "USER#" + user + "#IMPORT#" + importId;
  }

  public static String formatSk(String rowId) {
    return "ROW#" + rowId;
  }

  public static ImportRowItem create(
      String user,
      String importId,
      String rowId,
      Integer sourceRowNumber,
      String bankTransactionId,
      String date,
      Integer financialYear,
      String transactionType,
      String chequeNumber,
      String payee,
      String memo,
      String amount,
      String category,
      Integer version) {
    var item = new ImportRowItem();
    item.setPk(formatPk(user, importId));
    item.setSk(formatSk(rowId));
    item.setUser(user);
    item.setImportId(importId);
    item.setRowId(rowId);
    item.setSourceRowNumber(sourceRowNumber);
    item.setBankTransactionId(bankTransactionId);
    item.setDate(date);
    item.setFinancialYear(financialYear);
    item.setTransactionType(transactionType);
    item.setChequeNumber(chequeNumber);
    item.setPayee(payee);
    item.setMemo(memo);
    item.setAmount(amount);
    item.setCategory(category);
    item.setVersion(version);
    return item;
  }
}
