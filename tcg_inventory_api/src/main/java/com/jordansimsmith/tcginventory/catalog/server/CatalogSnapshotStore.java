package com.jordansimsmith.tcginventory.catalog.server;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import javax.annotation.Nullable;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

public class CatalogSnapshotStore {
  public record StoredSnapshot(CatalogSnapshot snapshot, String eTag) {}

  private final S3Client s3Client;
  private final String bucket;
  private final CatalogRepository catalogRepository;
  private final TcgCsvCatalogArtifactCodec artifactCodec;
  private final CatalogSnapshotCodec catalogSnapshotCodec;

  public CatalogSnapshotStore(
      S3Client s3Client,
      String bucket,
      CatalogRepository catalogRepository,
      TcgCsvCatalogArtifactCodec artifactCodec,
      CatalogSnapshotCodec catalogSnapshotCodec) {
    this.s3Client = s3Client;
    this.bucket = bucket;
    this.catalogRepository = catalogRepository;
    this.artifactCodec = artifactCodec;
    this.catalogSnapshotCodec = catalogSnapshotCodec;
  }

  public CatalogSnapshotItem createSnapshot(TcgCsvCatalogSnapshot snapshot) throws IOException {
    var existing = catalogRepository.getSnapshot(snapshot.game(), snapshot.snapshotId(), 1);
    if (existing != null) {
      return existing;
    }

    var candidateBytes = artifactCodec.encodeGzip(snapshot);
    var s3Key = key(snapshot.game(), snapshot.snapshotId());
    var storedBytes = createArtifact(s3Key, candidateBytes);
    var storedSnapshot = artifactCodec.decodeGzip(storedBytes);
    var item =
        CatalogSnapshotItem.create(
            1,
            storedSnapshot.game(),
            storedSnapshot.snapshotId(),
            Instant.ofEpochSecond(storedSnapshot.sourceUpdatedAt()),
            Instant.ofEpochSecond(storedSnapshot.createdAt()),
            null,
            s3Key,
            checksum(storedBytes));
    return catalogRepository.createSnapshot(item);
  }

  public TcgCsvCatalogSnapshot getSnapshot(CatalogSnapshotItem item) throws IOException {
    return artifactCodec.decodeGzip(getObject(item.getS3Key()));
  }

  public CatalogSnapshot getPublishedSnapshot(CatalogSnapshotItem item) throws IOException {
    return catalogSnapshotCodec.decodeGzip(getObject(item.getS3Key()));
  }

  @Nullable
  public StoredSnapshot getSnapshot(String game, String snapshotId) throws IOException {
    try {
      var response =
          s3Client.getObjectAsBytes(
              GetObjectRequest.builder().bucket(bucket).key(catalogKey(game, snapshotId)).build());
      var bytes = response.asByteArray();
      return new StoredSnapshot(catalogSnapshotCodec.decodeGzip(bytes), response.response().eTag());
    } catch (NoSuchKeyException e) {
      return null;
    }
  }

  public void updateSnapshot(CatalogSnapshot snapshot, @Nullable String eTag) throws IOException {
    var bytes = catalogSnapshotCodec.encodeGzip(snapshot);
    var request =
        PutObjectRequest.builder()
            .bucket(bucket)
            .key(catalogKey(snapshot.game(), snapshot.snapshotId()))
            .contentType("application/gzip");
    if (eTag == null) {
      request.ifNoneMatch("*");
    } else {
      request.ifMatch(eTag);
    }
    s3Client.putObject(request.build(), RequestBody.fromBytes(bytes));
  }

  public CatalogSnapshotItem publishSnapshot(CatalogSnapshot snapshot, Instant scheduledAt) {
    var s3Key = catalogKey(snapshot.game(), snapshot.snapshotId());
    var bytes = getObject(s3Key);
    var item =
        CatalogSnapshotItem.create(
            2,
            snapshot.game(),
            snapshot.snapshotId(),
            null,
            Instant.ofEpochSecond(snapshot.createdAt()),
            scheduledAt,
            s3Key,
            checksum(bytes));
    return catalogRepository.createSnapshot(item);
  }

  public static String key(String game, String snapshotId) {
    return "catalogs/tcgcsv/%s/snapshots/%s.json.gz".formatted(game, snapshotId);
  }

  public static String catalogKey(String game, String snapshotId) {
    return "catalogs/v2/%s/snapshots/%s/snapshot.json.gz".formatted(game, snapshotId);
  }

  private byte[] createArtifact(String s3Key, byte[] candidateBytes) {
    try {
      s3Client.putObject(
          PutObjectRequest.builder()
              .bucket(bucket)
              .key(s3Key)
              .contentType("application/gzip")
              .ifNoneMatch("*")
              .build(),
          RequestBody.fromBytes(candidateBytes));
      return candidateBytes;
    } catch (S3Exception e) {
      if (e.statusCode() != 412) {
        throw e;
      }
      return getObject(s3Key);
    }
  }

  private byte[] getObject(String s3Key) {
    return s3Client
        .getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(s3Key).build())
        .asByteArray();
  }

  private String checksum(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }
}
