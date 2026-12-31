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

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String transactionId;
  private @Nullable String bankAccount;
  private @Nullable String bankTransactionId;
  private @Nullable String date;
  private @Nullable String transactionType;
  private @Nullable String chequeNumber;
  private @Nullable String payee;
  private @Nullable String memo;
  private @Nullable String amount;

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

  @DynamoDbAttribute(TRANSACTION_ID)
  public String getTransactionId() {
    return Objects.requireNonNull(transactionId);
  }

  public void setTransactionId(String transactionId) {
    this.transactionId = transactionId;
  }

  @DynamoDbAttribute(BANK_ACCOUNT)
  public String getBankAccount() {
    return Objects.requireNonNull(bankAccount);
  }

  public void setBankAccount(String bankAccount) {
    this.bankAccount = bankAccount;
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
