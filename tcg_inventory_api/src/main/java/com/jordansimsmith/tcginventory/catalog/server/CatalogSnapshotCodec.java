package com.jordansimsmith.tcginventory.catalog.server;

import static com.google.common.base.Preconditions.checkArgument;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class CatalogSnapshotCodec {
  private final ObjectMapper objectMapper;

  public CatalogSnapshotCodec(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public byte[] encodeGzip(CatalogSnapshot snapshot) throws IOException {
    var output = new ByteArrayOutputStream();
    try (var gzip = new GZIPOutputStream(output)) {
      gzip.write(
          objectMapper
              .writer()
              .without(SerializationFeature.INDENT_OUTPUT)
              .writeValueAsBytes(snapshot));
    }
    return output.toByteArray();
  }

  public CatalogSnapshot decodeGzip(byte[] bytes) throws IOException {
    try (var gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
      var snapshot = objectMapper.readValue(gzip, CatalogSnapshot.class);
      checkArgument(snapshot.schemaVersion() == 2, "unsupported catalog schema version");
      return snapshot;
    }
  }
}
