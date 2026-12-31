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
public class ImportItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String IMPORT_ID = "import_id";
  public static final String FILENAME = "filename";
  public static final String SOURCE_BYTE_COUNT = "source_byte_count";
  public static final String BANK_ACCOUNT = "bank_account";
  public static final String STATUS = "status";
  public static final String SOURCE_ROW_COUNT = "source_row_count";
  public static final String DUPLICATE_ROW_COUNT = "duplicate_row_count";
  public static final String EXCLUDED_ROW_COUNT = "excluded_row_count";
  public static final String NEW_ROW_COUNT = "new_row_count";
  public static final String WRITTEN_ROW_COUNT = "written_row_count";
  public static final String CREATED_AT = "created_at";
  public static final String UPDATED_AT = "updated_at";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String importId;
  private @Nullable String filename;
  private @Nullable Integer sourceByteCount;
  private @Nullable String bankAccount;
  private @Nullable String status;
  private @Nullable Integer sourceRowCount;
  private @Nullable Integer duplicateRowCount;
  private @Nullable Integer excludedRowCount;
  private @Nullable Integer newRowCount;
  private @Nullable Integer writtenRowCount;
  private @Nullable Long createdAt;
  private @Nullable Long updatedAt;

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

  @DynamoDbAttribute(FILENAME)
  public String getFilename() {
    return Objects.requireNonNull(filename);
  }

  public void setFilename(String filename) {
    this.filename = filename;
  }

  @DynamoDbAttribute(SOURCE_BYTE_COUNT)
  public Integer getSourceByteCount() {
    return Objects.requireNonNull(sourceByteCount);
  }

  public void setSourceByteCount(Integer sourceByteCount) {
    this.sourceByteCount = sourceByteCount;
  }

  @DynamoDbAttribute(BANK_ACCOUNT)
  @Nullable
  public String getBankAccount() {
    return bankAccount;
  }

  public void setBankAccount(@Nullable String bankAccount) {
    this.bankAccount = bankAccount;
  }

  @DynamoDbAttribute(STATUS)
  public String getStatus() {
    return Objects.requireNonNull(status);
  }

  public void setStatus(String status) {
    this.status = status;
  }

  @DynamoDbAttribute(SOURCE_ROW_COUNT)
  @Nullable
  public Integer getSourceRowCount() {
    return sourceRowCount;
  }

  public void setSourceRowCount(@Nullable Integer sourceRowCount) {
    this.sourceRowCount = sourceRowCount;
  }

  @DynamoDbAttribute(DUPLICATE_ROW_COUNT)
  @Nullable
  public Integer getDuplicateRowCount() {
    return duplicateRowCount;
  }

  public void setDuplicateRowCount(@Nullable Integer duplicateRowCount) {
    this.duplicateRowCount = duplicateRowCount;
  }

  @DynamoDbAttribute(EXCLUDED_ROW_COUNT)
  @Nullable
  public Integer getExcludedRowCount() {
    return excludedRowCount;
  }

  public void setExcludedRowCount(@Nullable Integer excludedRowCount) {
    this.excludedRowCount = excludedRowCount;
  }

  @DynamoDbAttribute(NEW_ROW_COUNT)
  @Nullable
  public Integer getNewRowCount() {
    return newRowCount;
  }

  public void setNewRowCount(@Nullable Integer newRowCount) {
    this.newRowCount = newRowCount;
  }

  @DynamoDbAttribute(WRITTEN_ROW_COUNT)
  public Integer getWrittenRowCount() {
    return Objects.requireNonNull(writtenRowCount);
  }

  public void setWrittenRowCount(Integer writtenRowCount) {
    this.writtenRowCount = writtenRowCount;
  }

  @DynamoDbAttribute(CREATED_AT)
  public Long getCreatedAt() {
    return Objects.requireNonNull(createdAt);
  }

  public void setCreatedAt(Long createdAt) {
    this.createdAt = createdAt;
  }

  @DynamoDbAttribute(UPDATED_AT)
  public Long getUpdatedAt() {
    return Objects.requireNonNull(updatedAt);
  }

  public void setUpdatedAt(Long updatedAt) {
    this.updatedAt = updatedAt;
  }

  public static String formatPk(String user) {
    return "USER#" + user + "#IMPORTS";
  }

  public static String formatSk(String importId) {
    return "IMPORT#" + importId;
  }

  public static ImportItem create(
      String user,
      String importId,
      String filename,
      Integer sourceByteCount,
      @Nullable String bankAccount,
      String status,
      @Nullable Integer sourceRowCount,
      @Nullable Integer duplicateRowCount,
      @Nullable Integer excludedRowCount,
      @Nullable Integer newRowCount,
      Integer writtenRowCount,
      Long createdAt,
      Long updatedAt) {
    var item = new ImportItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(importId));
    item.setUser(user);
    item.setImportId(importId);
    item.setFilename(filename);
    item.setSourceByteCount(sourceByteCount);
    item.setBankAccount(bankAccount);
    item.setStatus(status);
    item.setSourceRowCount(sourceRowCount);
    item.setDuplicateRowCount(duplicateRowCount);
    item.setExcludedRowCount(excludedRowCount);
    item.setNewRowCount(newRowCount);
    item.setWrittenRowCount(writtenRowCount);
    item.setCreatedAt(createdAt);
    item.setUpdatedAt(updatedAt);
    return item;
  }
}
