package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.CatalogPrinting;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.time.FakeClock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class CatalogSnapshotPrintingLookupTest {
  private final CatalogRepository repository = mock(CatalogRepository.class);
  private final CatalogSnapshotStore store = mock(CatalogSnapshotStore.class);
  private final FakeClock clock = new FakeClock();
  private final CatalogSnapshotReader reader = new CatalogSnapshotReader(repository, store, clock);
  private final CatalogSnapshotPrintingLookup lookup = new CatalogSnapshotPrintingLookup(reader);

  @Test
  void getCardShouldUseLowestFetchIdForMetadataAndRetainAllFinishesAndMappings() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    var normal = product("a-normal", "Grass Energy", "one", "normal", Map.of("tcgId", "123"));
    var holo =
        product("z-holo", "Grass Energy (Sequin Holo)", "two", "holofoil", Map.of("tcgId", "123"));
    var otherHolo = product("b-holo", "Different name", "two", "holofoil", Map.of("tcgId", "123"));
    seedSnapshot(game, "first", List.of(holo, normal, otherHolo));

    // act
    var response = lookup.getCard(game, "123");
    verify(repository).getLatestSnapshot(game.id(), 2);
    verify(store).getPublishedSnapshot(any(CatalogSnapshotItem.class));
    var card = response.card();
    seedSnapshot(game, "second", List.of(otherHolo, normal, holo));
    clock.setTime(clock.now().plusSeconds(300));
    var reordered = lookup.getCard(game, "123");

    // assert
    assertThat(card.name()).isEqualTo("Grass Energy");
    assertThat(card.setCode()).isNull();
    assertThat(card.setName()).isEqualTo("First Set");
    assertThat(card.collectorNumber()).isEqualTo("number-a-normal");
    assertThat(card.availableFinishes()).containsExactly("normal", "holofoil");
    assertThat(response.fetchTcgCards().get("normal"))
        .containsExactly(new FetchTcgCard("a-normal", "one"));
    assertThat(response.fetchTcgCards().get("holofoil"))
        .containsExactly(new FetchTcgCard("b-holo", "two"), new FetchTcgCard("z-holo", "two"));
    assertThat(reordered.card()).isEqualTo(card);
    assertThat(reordered.fetchTcgCards()).isEqualTo(response.fetchTcgCards());
  }

  @Test
  void getCardShouldUseApplicationIdentityAndImageSourceForEveryGame() throws Exception {
    // arrange
    var product =
        product(
            "fetch:card",
            "Pikachu",
            "one",
            "normal",
            Map.of("tcgId", "123", "scryfallId", "scryfall-id"));
    var games =
        List.of(
            FakeGamesService.MAGIC_THE_GATHERING,
            FakeGamesService.POKEMON_ENGLISH,
            FakeGamesService.POKEMON_JAPANESE,
            FakeGamesService.POKEMON_CHINESE);
    var externalIds =
        Map.of(
            "mtg",
            "scryfall-id",
            "pokemon",
            "123",
            "pokemon_jp",
            "123",
            "pokemon_cn",
            "fetch:card");
    var cards = new ArrayList<Card>();

    // act
    for (var game : games) {
      seedSnapshot(game, "snapshot", List.of(product));
      cards.add(lookup.getCard(game, Objects.requireNonNull(externalIds.get(game.id()))).card());
    }

    // assert
    assertThat(cards)
        .extracting(Card::externalId)
        .containsExactly("scryfall-id", "123", "123", "fetch:card");
    assertThat(cards.get(0).imageUrls().small())
        .isEqualTo("https://api.scryfall.com/cards/scryfall-id?format=image&version=small");
    assertThat(cards.get(0).imageUrls().normal())
        .isEqualTo("https://api.scryfall.com/cards/scryfall-id?format=image&version=normal");
    for (var card : cards.subList(1, 3)) {
      assertThat(card.imageUrls().small())
          .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/123_200w.jpg");
      assertThat(card.imageUrls().normal())
          .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/123_in_1000x1000.jpg");
    }
    assertThat(cards.get(3).imageUrls().small())
        .isEqualTo("https://images.example/fetch:card-small");
    assertThat(cards.get(3).imageUrls().normal())
        .isEqualTo("https://images.example/fetch:card-large");
  }

  @Test
  void findCardsShouldPreserveRequestedOrderAndOmitMissingIdsWithoutChangingOpaqueIds()
      throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    seedSnapshot(
        game,
        "snapshot",
        List.of(
            product("a", "Pikachu", "one", "normal", Map.of("tcgId", "25")),
            product("b", "Raichu", "two", "normal", Map.of("tcgId", "025")),
            product("c", "No reference", "one", "normal", Map.of("scryfallId", "unrelated"))));

    // act
    var cards = lookup.findCards(game, List.of("missing", "025", "25", "025"));

    // assert
    assertThat(cards).extracting(CatalogPrinting::externalId).containsExactly("025", "25");
    assertThat(cards).extracting(CatalogPrinting::name).containsExactly("Raichu", "Pikachu");
    assertThat(lookup.findCards(game, List.of())).isEmpty();
    assertThat(reader.getSnapshot(game.id()).productsById()).containsKey("c");
    assertThatThrownBy(() -> lookup.getCard(game, "c")).isInstanceOf(NotFoundException.class);
  }

  @Test
  void searchCardsShouldMatchUnderlyingNamesAndFinishThenReturnCanonicalCardsOnce()
      throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    seedSnapshot(
        game,
        "snapshot",
        List.of(
            product("a", "Grass", "one", "normal", Map.of("tcgId", "123")),
            product("b", "Grass (Sequin Holo)", "two", "holofoil", Map.of("tcgId", "123")),
            product("c", "Grass Sequin", "two", "holofoil", Map.of("tcgId", "123")),
            product("d", "Grass Sequin", "one", "holofoil", Map.of("tcgId", "2")),
            product("e", "Grass Sequin", "one", "holofoil", Map.of("tcgId", "10")),
            product("f", "Grass Sequin", "one", "normal", Map.of()),
            product("g", "Water", "one", "normal", Map.of("tcgId", "5"))));

    // act
    var first = lookup.searchCards(game, "SEQUIN", "holofoil", 2, null);
    var second = lookup.searchCards(game, "SEQUIN", "holofoil", 2, first.nextContinuation());
    var normal = lookup.searchCards(game, "SEQUIN", "normal", 20, null);

    // assert
    assertThat(first.cards()).extracting(Card::externalId).containsExactly("10", "123");
    assertThat(first.cards().get(1).name()).isEqualTo("Grass");
    assertThat(first.cards().get(1).availableFinishes()).containsExactly("normal", "holofoil");
    assertThat(first.cards().get(1).imageUrls().small())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/123_200w.jpg");
    assertThat(first.nextContinuation()).isNotNull();
    assertThat(second.cards()).extracting(Card::externalId).containsExactly("2");
    assertThat(second.nextContinuation()).isNull();
    assertThat(normal.cards()).isEmpty();
    assertThat(normal.nextContinuation()).isNull();
  }

  @Test
  void findCardAlternativesShouldUnionAllAnchorGroupsAndKeepAnchorFirst() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    seedSnapshot(
        game,
        "snapshot",
        List.of(
            product("a", "Grass", "one", "normal", Map.of("tcgId", "30")),
            product("b", "Psychic", "two", "holofoil", Map.of("tcgId", "30")),
            product("c", "Psychic (Master Ball Pattern)", "two", "holofoil", Map.of("tcgId", "20")),
            product("d", "Psychic - Alternate Art", "one", "holofoil", Map.of("tcgId", "2")),
            product("e", "Grass", "one", "normal", Map.of("tcgId", "10")),
            product("f", "Water", "one", "holofoil", Map.of("tcgId", "1")),
            product("g", "Psychic", "one", "holofoil", Map.of("tcgId", "20"))));

    // act
    var first = lookup.findCardAlternatives(game, "30", "holofoil", 2, null);
    var second = lookup.findCardAlternatives(game, "30", "holofoil", 2, first.nextContinuation());

    // assert
    assertThat(first.cards()).extracting(Card::externalId).containsExactly("30", "2");
    assertThat(first.cards().getFirst().name()).isEqualTo("Grass");
    assertThat(second.cards()).extracting(Card::externalId).containsExactly("20");
    assertThat(second.nextContinuation()).isNull();
    assertThatThrownBy(() -> lookup.findCardAlternatives(game, "missing", "holofoil", 20, null))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void findCardAlternativesShouldFindOtherPrintingsWhenAnchorDoesNotSupportFinish()
      throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_JAPANESE;
    seedSnapshot(
        game,
        "snapshot",
        List.of(
            product("a", "Pikachu", "one", "holofoil", Map.of("tcgId", "1")),
            product("b", "Pikachu (Other Pattern)", "two", "normal", Map.of("tcgId", "2"))));

    // act
    var response = lookup.findCardAlternatives(game, "1", "normal", 20, null);

    // assert
    assertThat(response.cards()).extracting(Card::externalId).containsExactly("2");
  }

  @Test
  void getCardShouldDeduplicateMappingsWithoutLosingDistinctCandidates() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    var first = product("a", "Pikachu", "one", "normal", Map.of("tcgId", "1"));
    var alias =
        new CatalogSnapshot.Product(
            "alias",
            first.name(),
            first.language(),
            first.setId(),
            first.collectorNumber(),
            first.availableFinishes(),
            first.fetchTcgCards(),
            first.externalReferences(),
            first.alternativeGroupIds(),
            first.images());
    seedSnapshot(
        game,
        "snapshot",
        List.of(alias, product("b", "Pikachu", "two", "normal", Map.of("tcgId", "1")), first));

    // act
    var mappings = lookup.getCard(game, "1").fetchTcgCards();

    // assert
    assertThat(mappings.get("normal"))
        .containsExactly(new FetchTcgCard("a", "one"), new FetchTcgCard("b", "two"));
    assertThatThrownBy(() -> mappings.clear()).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> Objects.requireNonNull(mappings.get("normal")).clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void getCardShouldAllowMissingCnImagesAndKeepMappings() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_CHINESE;
    var product =
        new CatalogSnapshot.Product(
            "fetch-id",
            "Pikachu",
            "zh-Hans",
            "one",
            "25",
            List.of("normal"),
            Map.of("normal", new CatalogSnapshot.FetchTcgCard("fetch-id", "one")),
            Map.of(),
            List.of("catalog:name:Pikachu"),
            new CatalogSnapshot.Images(null, null));
    seedSnapshot(game, "snapshot", List.of(product));

    // act
    var response = lookup.getCard(game, "fetch-id");
    var card = response.card();

    // assert
    assertThat(card.imageUrls().small()).isNull();
    assertThat(card.imageUrls().normal()).isNull();
    assertThat(response.fetchTcgCards().get("normal"))
        .containsExactly(new FetchTcgCard("fetch-id", "one"));
  }

  @Test
  void etchedShouldResolveThroughFoilSnapshotAlias() throws Exception {
    // arrange
    var game = FakeGamesService.MAGIC_THE_GATHERING;
    var fetchCard = new CatalogSnapshot.FetchTcgCard("fetch-id", "one");
    var foilCard =
        new CatalogSnapshot.Product(
            "fetch-id",
            "Lightning Bolt",
            "en",
            "one",
            "number-fetch-id",
            List.of("foil"),
            Map.of("foil", fetchCard),
            Map.of("scryfallId", "scryfall-id"),
            List.of(FetchTcgCatalogNormalizer.getAlternativeGroupId("Lightning Bolt")),
            new CatalogSnapshot.Images(
                new CatalogSnapshot.Image(
                    "https://images.example/small", "https://images.example/large"),
                null));
    seedSnapshot(game, "snapshot", List.of(foilCard));

    // act
    var response = lookup.getCard(game, "scryfall-id");
    var card = response.card();
    var search = lookup.searchCards(game, "Lightning Bolt", "etched", 20, null);
    var alternatives = lookup.findCardAlternatives(game, "scryfall-id", "etched", 20, null);
    var mappings = response.fetchTcgCards();

    // assert
    assertThat(card.availableFinishes()).containsExactly("foil", "etched");
    assertThat(search.cards()).extracting(Card::externalId).containsExactly("scryfall-id");
    assertThat(alternatives.cards()).extracting(Card::externalId).containsExactly("scryfall-id");
    assertThat(mappings.get("foil"))
        .containsExactly(new FetchTcgCard(fetchCard.cardId(), fetchCard.setId()));
    assertThat(mappings.get("etched"))
        .containsExactly(new FetchTcgCard(fetchCard.cardId(), fetchCard.setId()));
  }

  @Test
  void searchCardsShouldRejectInvalidContinuationValues() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    seedSnapshot(
        game, "snapshot", List.of(product("a", "Pikachu", "one", "normal", Map.of("tcgId", "1"))));

    // act / assert
    for (var continuation : List.of("", "%", "MA", "LTE", "MTAw", "bm9wZQ")) {
      assertThatThrownBy(() -> lookup.searchCards(game, "Pika", "normal", 1, continuation))
          .isInstanceOf(BadRequestException.class);
    }
  }

  @Test
  void getCardShouldRefreshProjectionWhenPublishedSnapshotChanges() throws Exception {
    // arrange
    var game = FakeGamesService.POKEMON_ENGLISH;
    seedSnapshot(
        game, "first", List.of(product("a", "Old Name", "one", "normal", Map.of("tcgId", "1"))));
    var first = lookup.getCard(game, "1");
    seedSnapshot(
        game, "second", List.of(product("b", "New Name", "two", "holofoil", Map.of("tcgId", "1"))));
    clock.setTime(clock.now().plusSeconds(300));

    // act
    var refreshed = lookup.getCard(game, "1");
    var mappings = refreshed.fetchTcgCards();

    // assert
    assertThat(first.card().name()).isEqualTo("Old Name");
    assertThat(refreshed.card().name()).isEqualTo("New Name");
    assertThat(refreshed.card().setCode()).isEqualTo("TWO");
    assertThat(refreshed.card().availableFinishes()).containsExactly("holofoil");
    assertThat(mappings).containsOnlyKeys("holofoil");
    assertThat(mappings.get("holofoil")).containsExactly(new FetchTcgCard("b", "two"));
  }

  @Test
  void getCardShouldEncodeOpaqueIdsInExternalImageUrls() {
    // arrange
    var externalId = "id/with space?";

    // act
    var scryfall = CatalogImageUrls.getScryfallImages(externalId);
    var tcgPlayer = CatalogImageUrls.getTcgPlayerImages(externalId);

    // assert
    assertThat(scryfall.normal())
        .isEqualTo(
            "https://api.scryfall.com/cards/id%2Fwith%20space%3F?format=image&version=normal");
    assertThat(tcgPlayer.small())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/id%2Fwith%20space%3F_200w.jpg");
  }

  private void seedSnapshot(Game game, String snapshotId, List<CatalogSnapshot.Product> products)
      throws Exception {
    var snapshot =
        new CatalogSnapshot(
            2,
            game.id(),
            "fetchtcg",
            "fetchtcg",
            snapshotId,
            1,
            2,
            new CatalogSnapshot.SourceMetadata(
                "provider-game", "/v1/advanced-search", 100, 1, products.size(), 2),
            null,
            List.of(
                new CatalogSnapshot.CardSet("one", null, "First Set"),
                new CatalogSnapshot.CardSet("two", "TWO", "Second Set")),
            products);
    var item =
        CatalogSnapshotItem.create(
            2,
            game.id(),
            snapshotId,
            Instant.EPOCH,
            Instant.EPOCH,
            "snapshot-" + snapshotId,
            "checksum");
    when(repository.getLatestSnapshot(game.id(), 2)).thenReturn(item);
    when(store.getPublishedSnapshot(item)).thenReturn(snapshot);
  }

  private CatalogSnapshot.Product product(
      String id, String name, String setId, String finish, Map<String, String> references) {
    return new CatalogSnapshot.Product(
        id,
        name,
        "en",
        setId,
        "number-" + id,
        List.of(finish),
        Map.of(finish, new CatalogSnapshot.FetchTcgCard(id, setId)),
        references,
        List.of(FetchTcgCatalogNormalizer.getAlternativeGroupId(name)),
        new CatalogSnapshot.Images(
            new CatalogSnapshot.Image(
                "https://images.example/" + id + "-small",
                "https://images.example/" + id + "-large"),
            null));
  }
}
