package com.jordansimsmith.tcgaccounting.imports.server;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@NullMarked
public class ImportSourceStore {
  private final S3Client client;
  private final String bucket;

  public ImportSourceStore(S3Client client, String bucket) {
    this.client = client;
    this.bucket = bucket;
  }

  public void create(String user, String importId, byte[] source) {
    client.putObject(
        b ->
            b.bucket(bucket)
                .key(key(user, importId))
                .contentType("text/csv; charset=utf-8")
                .ifNoneMatch("*"),
        RequestBody.fromBytes(source));
  }

  public byte[] get(String user, String importId) {
    return client.getObjectAsBytes(b -> b.bucket(bucket).key(key(user, importId))).asByteArray();
  }

  private String key(String user, String importId) {
    return "users/"
        + Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(user.getBytes(StandardCharsets.UTF_8))
        + "/imports/"
        + importId
        + "/source.csv";
  }
}
