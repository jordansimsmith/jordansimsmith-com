package com.jordansimsmith.ankibackup;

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
public class AnkiBackupItem {
  public static final String DELIMITER = "#";
  public static final String USER_PREFIX = "USER" + DELIMITER;
  public static final String BACKUP_PREFIX = "BACKUP" + DELIMITER;

  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String BACKUP_ID = "backup_id";
  public static final String STATUS = "status";
  public static final String PROFILE_ID = "profile_id";
  public static final String S3_BUCKET = "s3_bucket";
  public static final String S3_KEY = "s3_key";
  public static final String UPLOAD_ID = "upload_id";
  public static final String PART_SIZE_BYTES = "part_size_bytes";
  public static final String SIZE_BYTES = "size_bytes";
  public static final String SHA256 = "sha256";
  public static final String CREATED_AT = "created_at";
  public static final String COMPLETED_AT = "completed_at";
  public static final String EXPIRES_AT = "expires_at";
  public static final String TTL = "ttl";

  public static final String STATUS_PENDING = "PENDING";
  public static final String STATUS_COMPLETED = "COMPLETED";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String backupId;
  private @Nullable String status;
  private @Nullable String profileId;
  private @Nullable String s3Bucket;
  private @Nullable String s3Key;
  private @Nullable String uploadId;
  private @Nullable Long partSizeBytes;
  private @Nullable Long sizeBytes;
  private @Nullable String sha256;
  private @Nullable Instant createdAt;
  private @Nullable Instant completedAt;
  private @Nullable Instant expiresAt;
  private @Nullable Long ttl;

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

  @DynamoDbAttribute(BACKUP_ID)
  public String getBackupId() {
    return Objects.requireNonNull(backupId);
  }

  public void setBackupId(String backupId) {
    this.backupId = backupId;
  }

  @DynamoDbAttribute(STATUS)
  public String getStatus() {
    return Objects.requireNonNull(status);
  }

  public void setStatus(String status) {
    this.status = status;
  }

  @DynamoDbAttribute(PROFILE_ID)
  public String getProfileId() {
    return Objects.requireNonNull(profileId);
  }

  public void setProfileId(String profileId) {
    this.profileId = profileId;
  }

  @DynamoDbAttribute(S3_BUCKET)
  public String getS3Bucket() {
    return Objects.requireNonNull(s3Bucket);
  }

  public void setS3Bucket(String s3Bucket) {
    this.s3Bucket = s3Bucket;
  }

  @DynamoDbAttribute(S3_KEY)
  public String getS3Key() {
    return Objects.requireNonNull(s3Key);
  }

  public void setS3Key(String s3Key) {
    this.s3Key = s3Key;
  }

  @DynamoDbAttribute(UPLOAD_ID)
  public String getUploadId() {
    return Objects.requireNonNull(uploadId);
  }

  public void setUploadId(String uploadId) {
    this.uploadId = uploadId;
  }

  @DynamoDbAttribute(PART_SIZE_BYTES)
  public Long getPartSizeBytes() {
    return Objects.requireNonNull(partSizeBytes);
  }

  public void setPartSizeBytes(Long partSizeBytes) {
    this.partSizeBytes = partSizeBytes;
  }

  @DynamoDbAttribute(SIZE_BYTES)
  public Long getSizeBytes() {
    return Objects.requireNonNull(sizeBytes);
  }

  public void setSizeBytes(Long sizeBytes) {
    this.sizeBytes = sizeBytes;
  }

  @DynamoDbAttribute(SHA256)
  public String getSha256() {
    return Objects.requireNonNull(sha256);
  }

  public void setSha256(String sha256) {
    this.sha256 = sha256;
  }

  @DynamoDbAttribute(CREATED_AT)
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  public Instant getCreatedAt() {
    return Objects.requireNonNull(createdAt);
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  @DynamoDbAttribute(COMPLETED_AT)
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  public @Nullable Instant getCompletedAt() {
    return completedAt;
  }

  public void setCompletedAt(@Nullable Instant completedAt) {
    this.completedAt = completedAt;
  }

  @DynamoDbAttribute(EXPIRES_AT)
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  public Instant getExpiresAt() {
    return Objects.requireNonNull(expiresAt);
  }

  public void setExpiresAt(Instant expiresAt) {
    this.expiresAt = expiresAt;
  }

  @DynamoDbAttribute(TTL)
  public Long getTtl() {
    return Objects.requireNonNull(ttl);
  }

  public void setTtl(Long ttl) {
    this.ttl = ttl;
  }

  public static String formatPk(String user) {
    return USER_PREFIX + user;
  }

  public static String formatSk(String backupId) {
    return BACKUP_PREFIX + backupId;
  }

  public static AnkiBackupItem create(
      String user,
      String backupId,
      String profileId,
      String s3Bucket,
      String s3Key,
      String uploadId,
      long partSizeBytes,
      long sizeBytes,
      String sha256,
      Instant createdAt,
      Instant expiresAt) {
    var item = new AnkiBackupItem();
    item.setPk(formatPk(user));
    item.setSk(formatSk(backupId));
    item.setBackupId(backupId);
    item.setStatus(STATUS_PENDING);
    item.setProfileId(profileId);
    item.setS3Bucket(s3Bucket);
    item.setS3Key(s3Key);
    item.setUploadId(uploadId);
    item.setPartSizeBytes(partSizeBytes);
    item.setSizeBytes(sizeBytes);
    item.setSha256(sha256);
    item.setCreatedAt(createdAt);
    item.setExpiresAt(expiresAt);
    item.setTtl(expiresAt.getEpochSecond());
    return item;
  }
}
