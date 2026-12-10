package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class FetchTcgCatalogNormalizerTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final FetchTcgCatalogNormalizer normalizer = new FetchTcgCatalogNormalizer();

  @Test
  void normalizeShouldPreservePatternIdentitiesAndGroupSameNameAcrossSets() throws Exception {
    // arrange
    var cards = new ArrayList<CatalogCard>();
    for (var code : List.of("standard", "PBP", "MBP")) {
      var set =
          new CatalogCard.CatalogSet(
              code.equals("standard") ? "1" : "2",
              null,
              code.equals("standard") ? "Other Set" : "Collect 151");
      cards.add(
          new CatalogCard(
              "pkcn:001_" + code,
              "Bulbasaur",
              "pkcn",
              set,
              "001/151",
              code.equals("standard") ? "normal" : "holofoil",
              new CatalogCard.PrintVersion(code, null),
              "https://images.example/" + code + ".png",
              null,
              null,
              null,
              Map.of("tcgId", "shared-product-id"),
              code.equals("standard") ? 1 : 255647));
    }
    var page = new FindCatalogCardsResponse(cards, 0, 100, 1, 3, null);
    var start = Instant.parse("2026-12-10T00:00:00Z");

    // act
    var snapshot =
        normalizer.normalize(
            FakeGamesService.POKEMON_CHINESE,
            "snapshot",
            start,
            start.plusSeconds(60),
            List.of(page));
    var reversed =
        normalizer.normalize(
            FakeGamesService.POKEMON_CHINESE,
            "snapshot",
            start,
            start.plusSeconds(60),
            List.of(new FindCatalogCardsResponse(cards.reversed(), 0, 100, 1, 3, null)));

    // assert
    assertThat(reversed).isEqualTo(snapshot);
    assertThat(snapshot.sets())
        .extracting(CatalogSnapshot.CardSet::setId)
        .containsExactly("1", "2");
    assertThat(snapshot.products())
        .extracting(CatalogSnapshot.Product::externalId)
        .containsExactly("pkcn:001_MBP", "pkcn:001_PBP", "pkcn:001_standard");
    assertThat(snapshot.products())
        .allSatisfy(
            product ->
                assertThat(product.externalReferences())
                    .containsEntry("tcgId", "shared-product-id"));
    assertThat(snapshot.game()).isEqualTo(FakeGamesService.POKEMON_CHINESE.id());
    assertThat(snapshot.externalSource())
        .isEqualTo(FakeGamesService.POKEMON_CHINESE.externalSource());
    assertThat(snapshot.products()).hasSize(3);
    assertThat(snapshot.products())
        .extracting(CatalogSnapshot.Product::language)
        .containsOnly(FakeGamesService.POKEMON_CHINESE.language().code());
    assertThat(snapshot.products())
        .extracting(CatalogSnapshot.Product::name)
        .containsOnly("Bulbasaur");
    assertThat(snapshot.sets()).hasSize(2).allSatisfy(set -> assertThat(set.setCode()).isNull());
    assertThat(snapshot.products())
        .allSatisfy(
            product -> {
              assertThat(product.alternativeGroupIds()).containsExactly("catalog:name:Bulbasaur");
              assertThat(product.images().back()).isNull();
              assertThat(product.fetchTcgCards().values())
                  .containsExactly(
                      new CatalogSnapshot.FetchTcgCard(product.externalId(), product.setId()));
            });
    var codec = new CatalogSnapshotCodec(objectMapper);
    assertThat(codec.decodeGzip(codec.encodeGzip(snapshot))).isEqualTo(snapshot);
  }

  @Test
  void alternativeGroupIdShouldCarryForwardExactNormalizationForEveryGame() {
    // arrange
    var examples =
        Map.of(
            "Snorlax - Promo",
            "Snorlax",
            "Snorlax (Poke Ball Pattern)",
            "Snorlax",
            "Ho-Oh",
            "Ho-Oh",
            "Lightning Bolt (Borderless)",
            "Lightning Bolt",
            "Fire // Ice",
            "Fire // Ice",
            "  Pikachu  ",
            "Pikachu",
            "pikachu",
            "pikachu");

    // act / assert
    for (var entry : examples.entrySet()) {
      var name = entry.getKey();
      var normalized = entry.getValue();
      assertThat(FetchTcgCatalogNormalizer.getAlternativeGroupId(name))
          .isEqualTo("catalog:name:" + normalized);
    }
  }

  @Test
  void normalizeShouldRejectDuplicateProducts() {
    // arrange
    var card =
        new CatalogCard(
            "same",
            "Bulbasaur",
            "pkcn",
            new CatalogCard.CatalogSet("1", null, "Set"),
            "001/151",
            "normal",
            new CatalogCard.PrintVersion("standard", "standard"),
            null,
            null,
            null,
            null,
            Map.of(),
            1);
    var page = new FindCatalogCardsResponse(List.of(card, card, card), 0, 100, 1, 3, null);
    var start = Instant.parse("2026-12-10T00:00:00Z");

    // act / assert
    assertThatThrownBy(
            () ->
                normalizer.normalize(
                    FakeGamesService.POKEMON_CHINESE, "snapshot", start, start, List.of(page)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("duplicate FetchTCG product");
  }
}
