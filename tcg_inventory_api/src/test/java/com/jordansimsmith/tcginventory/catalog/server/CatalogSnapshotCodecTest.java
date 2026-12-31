package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class CatalogSnapshotCodecTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final CatalogSnapshotCodec codec = new CatalogSnapshotCodec(objectMapper);

  @Test
  void encodeGzipShouldPreserveExternalIdentitiesFinishMappingsAndCardSpecificBacks()
      throws Exception {
    // arrange
    for (var game : List.of("mtg", "pokemon")) {
      var foil = game.equals("mtg") ? "foil" : "holofoil";
      var image = new CatalogSnapshot.Image(null, "https://images.example/front.png");
      var back = new CatalogSnapshot.Image(null, "https://images.example/back.png");
      var product =
          new CatalogSnapshot.Product(
              "fetch-card-id",
              "Card",
              "en",
              "2587",
              "0001",
              List.of("normal", foil),
              Map.of(
                  "normal",
                  new CatalogSnapshot.FetchTcgCard("fetch:normal", "2587"),
                  foil,
                  new CatalogSnapshot.FetchTcgCard("fetch:foil", "2587")),
              Map.of(game.equals("mtg") ? "scryfallId" : "tcgId", "external-id"),
              List.of("catalog:name:Card"),
              new CatalogSnapshot.Images(image, back));
      var snapshot =
          new CatalogSnapshot(
              2,
              game,
              "fetchtcg",
              "fetchtcg",
              "snapshot",
              1,
              2,
              new CatalogSnapshot.SourceMetadata(
                  "provider-game", "/v1/advanced-search", 100, 1, 1, 1),
              null,
              List.of(new CatalogSnapshot.CardSet("2587", null, "Set")),
              List.of(product));

      // act
      var bytes = codec.encodeGzip(snapshot);
      var decoded = codec.decodeGzip(bytes);

      // assert
      assertThat(decoded).isEqualTo(snapshot);
      assertThat(codec.encodeGzip(decoded)).isEqualTo(bytes);
      try (var gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
        var json = objectMapper.readTree(gzip);
        assertThat(json.required("products").get(0).required("images").has("front")).isTrue();
        assertThat(json.required("products").get(0).required("images").has("back")).isTrue();
        assertThat(json.required("sets").get(0).required("set_code").isNull()).isTrue();
        assertThat(json.required("products").get(0).required("external_references"))
            .isEqualTo(
                objectMapper.readTree(
                    "{\"" + (game.equals("mtg") ? "scryfallId" : "tcgId") + "\":\"external-id\"}"));
      }
    }
  }

  @Test
  void decodeGzipShouldRejectUnsupportedSchema() throws Exception {
    // arrange
    var output = new ByteArrayOutputStream();
    try (var gzip = new GZIPOutputStream(output)) {
      gzip.write("{\"schema_version\":99}".getBytes(StandardCharsets.UTF_8));
    }

    // act / assert
    assertThatThrownBy(() -> codec.decodeGzip(output.toByteArray()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("unsupported catalog schema");
  }
}
