package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import javax.annotation.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
public class CatalogSnapshotItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String GAME = "game";
  public static final String SCHEMA_VERSION = "schema_version";
  public static final String SNAPSHOT_ID = "snapshot_id";
  public static final String SOURCE_UPDATED_AT = "source_updated_at";
  public static final String SCHEDULED_AT = "scheduled_at";
  public static final String CREATED_AT = "created_at";
  public static final String S3_KEY = "s3_key";
  public static final String CHECKSUM_SHA256 = "checksum_sha256";
  public static final String SNAPSHOT_PREFIX = "SNAPSHOT#";
  public static final String CATALOG_PREFIX = "CATALOG#";

  private String pk;
  private String sk;
  private String game;
  private int schemaVersion;
  private String snapshotId;
  private Instant sourceUpdatedAt;
  private Instant scheduledAt;
  private Instant createdAt;
  private String s3Key;
  private String checksumSha256;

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

  @DynamoDbAttribute(GAME)
  public String getGame() {
    return game;
  }

  public void setGame(String game) {
    this.game = game;
  }

  @DynamoDbAttribute(SCHEMA_VERSION)
  public int getSchemaVersion() {
    return schemaVersion;
  }

  public void setSchemaVersion(int schemaVersion) {
    this.schemaVersion = schemaVersion;
  }

  @DynamoDbAttribute(SNAPSHOT_ID)
  public String getSnapshotId() {
    return snapshotId;
  }

  public void setSnapshotId(String snapshotId) {
    this.snapshotId = snapshotId;
  }

  @Nullable
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(SOURCE_UPDATED_AT)
  public Instant getSourceUpdatedAt() {
    return sourceUpdatedAt;
  }

  public void setSourceUpdatedAt(@Nullable Instant sourceUpdatedAt) {
    this.sourceUpdatedAt = sourceUpdatedAt;
  }

  @Nullable
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(SCHEDULED_AT)
  public Instant getScheduledAt() {
    return scheduledAt;
  }

  public void setScheduledAt(@Nullable Instant scheduledAt) {
    this.scheduledAt = scheduledAt;
  }

  @DynamoDbConvertedBy(EpochSecondConverter.class)
  @DynamoDbAttribute(CREATED_AT)
  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(@Nullable Instant createdAt) {
    this.createdAt = createdAt;
  }

  @DynamoDbAttribute(S3_KEY)
  public String getS3Key() {
    return s3Key;
  }

  public void setS3Key(String s3Key) {
    this.s3Key = s3Key;
  }

  @DynamoDbAttribute(CHECKSUM_SHA256)
  public String getChecksumSha256() {
    return checksumSha256;
  }

  public void setChecksumSha256(String checksumSha256) {
    this.checksumSha256 = checksumSha256;
  }

  public static String formatPk(String game) {
    return CATALOG_PREFIX + game;
  }

  public static String formatPk(String game, int schemaVersion) {
    return schemaVersion == 1 ? formatPk(game) : CATALOG_PREFIX + "v" + schemaVersion + "#" + game;
  }

  public static String formatSk(String snapshotId) {
    return SNAPSHOT_PREFIX + snapshotId;
  }

  public static CatalogSnapshotItem create(
      int schemaVersion,
      String game,
      String snapshotId,
      @Nullable Instant sourceUpdatedAt,
      Instant createdAt,
      @Nullable Instant scheduledAt,
      String s3Key,
      String checksumSha256) {
    var item = new CatalogSnapshotItem();
    item.setPk(formatPk(game, schemaVersion));
    item.setSk(formatSk(snapshotId));
    item.setGame(game);
    item.setSchemaVersion(schemaVersion);
    item.setSnapshotId(snapshotId);
    item.setSourceUpdatedAt(sourceUpdatedAt);
    item.setCreatedAt(createdAt);
    item.setScheduledAt(scheduledAt);
    item.setS3Key(s3Key);
    item.setChecksumSha256(checksumSha256);
    return item;
  }
}
