package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbConvertedBy;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

@DynamoDbBean
@NullMarked
public class CatalogSnapshotItem {
  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String GAME = "game";
  public static final String SCHEMA_VERSION = "schema_version";
  public static final String SNAPSHOT_ID = "snapshot_id";
  public static final String SCHEDULED_AT = "scheduled_at";
  public static final String CREATED_AT = "created_at";
  public static final String S3_KEY = "s3_key";
  public static final String CHECKSUM_SHA256 = "checksum_sha256";
  public static final String SNAPSHOT_PREFIX = "SNAPSHOT#";
  public static final String CATALOG_PREFIX = "CATALOG#";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String game;
  private @Nullable Integer schemaVersion;
  private @Nullable String snapshotId;
  private @Nullable Instant scheduledAt;
  private @Nullable Instant createdAt;
  private @Nullable String s3Key;
  private @Nullable String checksumSha256;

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

  @DynamoDbAttribute(GAME)
  public String getGame() {
    return Objects.requireNonNull(game);
  }

  public void setGame(String game) {
    this.game = game;
  }

  @DynamoDbAttribute(SCHEMA_VERSION)
  public Integer getSchemaVersion() {
    return Objects.requireNonNull(schemaVersion);
  }

  public void setSchemaVersion(Integer schemaVersion) {
    this.schemaVersion = schemaVersion;
  }

  @DynamoDbAttribute(SNAPSHOT_ID)
  public @Nullable String getSnapshotId() {
    return snapshotId;
  }

  public void setSnapshotId(String snapshotId) {
    this.snapshotId = snapshotId;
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
    return Objects.requireNonNull(createdAt);
  }

  public void setCreatedAt(@Nullable Instant createdAt) {
    this.createdAt = createdAt;
  }

  @DynamoDbAttribute(S3_KEY)
  public @Nullable String getS3Key() {
    return s3Key;
  }

  public void setS3Key(String s3Key) {
    this.s3Key = s3Key;
  }

  @DynamoDbAttribute(CHECKSUM_SHA256)
  public String getChecksumSha256() {
    return Objects.requireNonNull(checksumSha256);
  }

  public void setChecksumSha256(String checksumSha256) {
    this.checksumSha256 = checksumSha256;
  }

  public static String formatPk(String game, int schemaVersion) {
    return CATALOG_PREFIX + "v" + schemaVersion + "#" + game;
  }

  public static String formatSk(String snapshotId) {
    return SNAPSHOT_PREFIX + snapshotId;
  }

  public static CatalogSnapshotItem create(
      int schemaVersion,
      String game,
      String snapshotId,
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
    item.setCreatedAt(createdAt);
    item.setScheduledAt(scheduledAt);
    item.setS3Key(s3Key);
    item.setChecksumSha256(checksumSha256);
    return item;
  }
}
