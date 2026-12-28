package com.jordansimsmith.tcgaccounting.imports.server;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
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

  private String pk;
  private String sk;
  private String user;
  private String importId;
  private String rowId;
  private Integer sourceRowNumber;
  private String bankTransactionId;
  private String date;
  private Integer financialYear;
  private String transactionType;
  private String chequeNumber;
  private String payee;
  private String memo;
  private String amount;
  private String category;
  private Integer version;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return pk;
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return sk;
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute(USER)
  public String getUser() {
    return user;
  }

  public void setUser(String user) {
    this.user = user;
  }

  @DynamoDbAttribute(IMPORT_ID)
  public String getImportId() {
    return importId;
  }

  public void setImportId(String importId) {
    this.importId = importId;
  }

  @DynamoDbAttribute(ROW_ID)
  public String getRowId() {
    return rowId;
  }

  public void setRowId(String rowId) {
    this.rowId = rowId;
  }

  @DynamoDbAttribute(SOURCE_ROW_NUMBER)
  public Integer getSourceRowNumber() {
    return sourceRowNumber;
  }

  public void setSourceRowNumber(Integer sourceRowNumber) {
    this.sourceRowNumber = sourceRowNumber;
  }

  @DynamoDbAttribute(BANK_TRANSACTION_ID)
  public String getBankTransactionId() {
    return bankTransactionId;
  }

  public void setBankTransactionId(String bankTransactionId) {
    this.bankTransactionId = bankTransactionId;
  }

  @DynamoDbAttribute(DATE)
  public String getDate() {
    return date;
  }

  public void setDate(String date) {
    this.date = date;
  }

  @DynamoDbAttribute(FINANCIAL_YEAR)
  public Integer getFinancialYear() {
    return financialYear;
  }

  public void setFinancialYear(Integer financialYear) {
    this.financialYear = financialYear;
  }

  @DynamoDbAttribute(TRANSACTION_TYPE)
  public String getTransactionType() {
    return transactionType;
  }

  public void setTransactionType(String transactionType) {
    this.transactionType = transactionType;
  }

  @DynamoDbAttribute(CHEQUE_NUMBER)
  public String getChequeNumber() {
    return chequeNumber;
  }

  public void setChequeNumber(String chequeNumber) {
    this.chequeNumber = chequeNumber;
  }

  @DynamoDbAttribute(PAYEE)
  public String getPayee() {
    return payee;
  }

  public void setPayee(String payee) {
    this.payee = payee;
  }

  @DynamoDbAttribute(MEMO)
  public String getMemo() {
    return memo;
  }

  public void setMemo(String memo) {
    this.memo = memo;
  }

  @DynamoDbAttribute(AMOUNT)
  public String getAmount() {
    return amount;
  }

  public void setAmount(String amount) {
    this.amount = amount;
  }

  @DynamoDbAttribute(CATEGORY)
  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  @DynamoDbAttribute(VERSION)
  public Integer getVersion() {
    return version;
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
