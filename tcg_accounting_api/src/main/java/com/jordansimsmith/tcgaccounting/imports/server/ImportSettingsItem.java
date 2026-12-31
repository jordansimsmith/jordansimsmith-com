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
public class ImportSettingsItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String BANK_ACCOUNT = "bank_account";
  public static final String CUTOFF_TRANSACTION_ID = "cutoff_transaction_id";
  public static final String ACTIVE_IMPORT_ID = "active_import_id";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String bankAccount;
  private @Nullable String activeImportId;
  private @Nullable String cutoffTransactionId;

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

  @DynamoDbAttribute(BANK_ACCOUNT)
  @Nullable
  public String getBankAccount() {
    return bankAccount;
  }

  public void setBankAccount(@Nullable String bankAccount) {
    this.bankAccount = bankAccount;
  }

  @DynamoDbAttribute(ACTIVE_IMPORT_ID)
  @Nullable
  public String getActiveImportId() {
    return activeImportId;
  }

  public void setActiveImportId(@Nullable String activeImportId) {
    this.activeImportId = activeImportId;
  }

  @DynamoDbAttribute(CUTOFF_TRANSACTION_ID)
  public String getCutoffTransactionId() {
    return Objects.requireNonNull(cutoffTransactionId);
  }

  public void setCutoffTransactionId(String cutoffTransactionId) {
    this.cutoffTransactionId = cutoffTransactionId;
  }

  public static String formatPk(String user) {
    return "USER#" + user + "#IMPORTS";
  }

  public static String formatSk() {
    return "SETTINGS";
  }

  public static ImportSettingsItem create(
      String user,
      @Nullable String bankAccount,
      @Nullable String activeImportId,
      String cutoffTransactionId) {
    var item = new ImportSettingsItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk());
    item.setUser(user);
    item.setBankAccount(bankAccount);
    item.setActiveImportId(activeImportId);
    item.setCutoffTransactionId(cutoffTransactionId);
    return item;
  }
}
