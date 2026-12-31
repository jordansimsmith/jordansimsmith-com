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
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@NullMarked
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
            null,
            List.of(page));
    var reversed =
        normalizer.normalize(
            FakeGamesService.POKEMON_CHINESE,
            "snapshot",
            start,
            start.plusSeconds(60),
            null,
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
        .containsExactly(
            "Bulbasaur (Master Ball Pattern)", "Bulbasaur (Poke Ball Pattern)", "Bulbasaur");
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

  @ParameterizedTest
  @CsvSource({
    "Onix, MBP, Onix (Master Ball Pattern)",
    "Onix, PBP, Onix (Poke Ball Pattern)",
    "Blipbug, RH, Blipbug (Reverse Holo)",
    "Venusaur V, JBP, Venusaur V (Jumbo Pack)",
    "Venusaur V, SLP, Venusaur V (Slim Pack)",
    "Leafeon, MH, Leafeon (Mirror Holo)",
    "Amoonguss (Master Ball Pattern), MBP, Amoonguss (Master Ball Pattern)",
    "Amoonguss (Poke Ball Pattern), PBP, Amoonguss (Poke Ball Pattern)",
    "Blipbug (Reverse Holo), RH, Blipbug (Reverse Holo)",
    "Venusaur V (Jumbo Pack), JBP, Venusaur V (Jumbo Pack)",
    "Venusaur V (Slim Pack), SLP, Venusaur V (Slim Pack)",
    "Leafeon (Mirror Holo), MH, Leafeon (Mirror Holo)",
    "Amoonguss (Master Ball Pattern) - Promo, MBP, Amoonguss (Master Ball Pattern) - Promo",
    "Amoonguss (Poke Ball Pattern) - Promo, PBP, Amoonguss (Poke Ball Pattern) - Promo",
    "Onix, standard, Onix",
    "Onix, other, Onix"
  })
  void normalizeShouldAppendMissingPrintVersionLabelsForKnownVersions(
      String name, String version, String expectedName) {
    // arrange
    var card =
        new CatalogCard(
            "card",
            name,
            "poke",
            new CatalogCard.CatalogSet("set", "BLK", "Black Bolt"),
            "011/086",
            "holofoil",
            new CatalogCard.PrintVersion(version, version),
            null,
            null,
            null,
            null,
            Map.of(),
            null);
    var page = new FindCatalogCardsResponse(List.of(card), 0, 100, 1, 1, null);
    var start = Instant.parse("2026-12-10T00:00:00Z");

    // act
    var snapshot =
        normalizer.normalize(
            FakeGamesService.POKEMON_ENGLISH, "snapshot", start, start, null, List.of(page));

    // assert
    assertThat(snapshot.products())
        .extracting(CatalogSnapshot.Product::name)
        .containsExactly(expectedName);
  }

  @Test
  void normalizeShouldPreserveFetchTcgFoilWithoutInventingEtched() {
    // arrange
    var card =
        new CatalogCard(
            "fetch-foil-card",
            "Lightning Bolt",
            "mtg",
            new CatalogCard.CatalogSet("one", "SET", "Set"),
            "1",
            "foil",
            null,
            null,
            null,
            null,
            null,
            Map.of("scryfallId", "scryfall-card"),
            null);
    var page = new FindCatalogCardsResponse(List.of(card), 0, 100, 1, 1, null);
    var start = Instant.parse("2026-12-10T00:00:00Z");

    // act
    var snapshot =
        normalizer.normalize(
            FakeGamesService.MAGIC_THE_GATHERING,
            "snapshot",
            start,
            start.plusSeconds(60),
            null,
            List.of(page));

    // assert
    assertThat(snapshot.products()).hasSize(1);
    assertThat(snapshot.products().getFirst().name()).isEqualTo("Lightning Bolt");
    assertThat(snapshot.products().getFirst().availableFinishes()).containsExactly("foil");
    assertThat(snapshot.products().getFirst().fetchTcgCards())
        .containsOnlyKeys("foil")
        .containsEntry("foil", new CatalogSnapshot.FetchTcgCard("fetch-foil-card", "one"));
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
                    FakeGamesService.POKEMON_CHINESE,
                    "snapshot",
                    start,
                    start,
                    null,
                    List.of(page)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("duplicate FetchTCG product");
  }

  @Test
  void normalizeShouldMergeBatchesAndRejectProductsAlreadyInPreviousSnapshot() {
    // arrange
    var cards = new ArrayList<CatalogCard>();
    for (var id : List.of("card-b", "card-a")) {
      cards.add(
          new CatalogCard(
              id,
              "Bulbasaur",
              "pkcn",
              new CatalogCard.CatalogSet(
                  "set", null, id.equals("card-a") ? "Updated Set" : "Original Set"),
              "1",
              "normal",
              null,
              null,
              null,
              null,
              null,
              Map.of(),
              null));
    }
    var start = Instant.parse("2026-12-10T00:00:00Z");
    var firstPage = new FindCatalogCardsResponse(List.of(cards.getFirst()), 0, 1, 2, 2, "next");
    var secondPage = new FindCatalogCardsResponse(List.of(cards.getLast()), 1, 1, 2, 2, null);
    var first =
        normalizer.normalize(
            FakeGamesService.POKEMON_CHINESE,
            "snapshot",
            start,
            start.plusSeconds(10),
            null,
            List.of(firstPage));

    // act
    var completed =
        normalizer.normalize(
            FakeGamesService.POKEMON_CHINESE,
            "snapshot",
            start,
            start.plusSeconds(20),
            first,
            List.of(secondPage));

    // assert
    assertThat(Objects.requireNonNull(first.captureProgress()).nextContinuation())
        .isEqualTo("next");
    assertThat(first.sourceMetadata().productCount()).isEqualTo(1);
    assertThat(completed.products())
        .extracting(CatalogSnapshot.Product::externalId)
        .containsExactly("card-a", "card-b");
    assertThat(completed.sets())
        .extracting(CatalogSnapshot.CardSet::setName)
        .containsExactly("Updated Set");
    assertThat(completed.sourceMetadata().pageCount()).isEqualTo(2);
    assertThat(completed.sourceMetadata().productCount()).isEqualTo(2);
    assertThat(Objects.requireNonNull(completed.captureProgress()).totalProducts()).isEqualTo(2);
    assertThat(Objects.requireNonNull(completed.captureProgress()).nextContinuation()).isNull();
    assertThatThrownBy(
            () ->
                normalizer.normalize(
                    FakeGamesService.POKEMON_CHINESE,
                    "snapshot",
                    start,
                    start.plusSeconds(20),
                    first,
                    List.of(firstPage)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("duplicate FetchTCG product");
  }
}
