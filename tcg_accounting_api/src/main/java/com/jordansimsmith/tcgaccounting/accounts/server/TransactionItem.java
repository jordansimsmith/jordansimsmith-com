package com.jordansimsmith.tcgaccounting.accounts.server;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class TransactionItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String TRANSACTION_ID = "transaction_id";
  public static final String BANK_ACCOUNT = "bank_account";
  public static final String BANK_TRANSACTION_ID = "bank_transaction_id";
  public static final String DATE = "date";
  public static final String TRANSACTION_TYPE = "transaction_type";
  public static final String CHEQUE_NUMBER = "cheque_number";
  public static final String PAYEE = "payee";
  public static final String MEMO = "memo";
  public static final String AMOUNT = "amount";

  private String pk;
  private String sk;
  private String user;
  private String transactionId;
  private String bankAccount;
  private String bankTransactionId;
  private String date;
  private String transactionType;
  private String chequeNumber;
  private String payee;
  private String memo;
  private String amount;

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

  @DynamoDbAttribute(TRANSACTION_ID)
  public String getTransactionId() {
    return transactionId;
  }

  public void setTransactionId(String transactionId) {
    this.transactionId = transactionId;
  }

  @DynamoDbAttribute(BANK_ACCOUNT)
  public String getBankAccount() {
    return bankAccount;
  }

  public void setBankAccount(String bankAccount) {
    this.bankAccount = bankAccount;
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

  public static String formatPk(String user) {
    return "USER#" + user + "#ACCOUNTS";
  }

  public static String formatSk(String transactionId) {
    return "TRANSACTION#" + transactionId;
  }

  public static TransactionItem create(
      String user,
      String transactionId,
      String bankAccount,
      String bankTransactionId,
      String date,
      String transactionType,
      String chequeNumber,
      String payee,
      String memo,
      String amount) {
    var item = new TransactionItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(transactionId));
    item.setUser(user);
    item.setTransactionId(transactionId);
    item.setBankAccount(bankAccount);
    item.setBankTransactionId(bankTransactionId);
    item.setDate(date);
    item.setTransactionType(transactionType);
    item.setChequeNumber(chequeNumber);
    item.setPayee(payee);
    item.setMemo(memo);
    item.setAmount(amount);
    return item;
  }
}
