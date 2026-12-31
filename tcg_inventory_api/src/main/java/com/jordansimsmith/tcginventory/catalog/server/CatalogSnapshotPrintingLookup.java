package com.jordansimsmith.tcginventory.catalog.server;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.CatalogPrinting;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesResponse;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsResponse;
import com.jordansimsmith.tcginventory.catalog.server.CatalogSnapshotReader.IndexedSnapshot;
import com.jordansimsmith.tcginventory.games.client.Finish;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class CatalogSnapshotPrintingLookup {
  private static final Map<String, Map<String, String>> FINISH_ALIASES =
      Map.of("mtg", Map.of("etched", "foil"));

  private final CatalogSnapshotReader reader;

  public CatalogSnapshotPrintingLookup(CatalogSnapshotReader reader) {
    this.reader = reader;
  }

  public GetCardResponse getCard(Game game, String externalId) throws ServiceException {
    var snapshot = reader.getSnapshot(game.id());
    var products = getProducts(game, snapshot, externalId);
    return new GetCardResponse(
        toCard(game, snapshot, externalId, products), getFetchTcgCards(game, products));
  }

  public List<CatalogPrinting> findCards(Game game, List<String> externalIds)
      throws ServiceUnavailableException {
    var snapshot = reader.getSnapshot(game.id());
    var groups = Objects.requireNonNull(snapshot.productsBySource().get(game.externalSource()));
    var printings = new ArrayList<CatalogPrinting>();
    for (var externalId : new LinkedHashSet<>(externalIds)) {
      var products = groups.get(externalId);
      if (products != null) {
        printings.add(toPrinting(toCard(game, snapshot, externalId, products)));
      }
    }
    return List.copyOf(printings);
  }

  public SearchCardsResponse searchCards(
      Game game, String query, String finish, int limit, @Nullable String continuation)
      throws ServiceException {
    var snapshot = reader.getSnapshot(game.id());
    var normalizedQuery = query.toLowerCase(Locale.ROOT);
    var matches = new ArrayList<String>();
    for (var entry :
        Objects.requireNonNull(snapshot.productsBySource().get(game.externalSource())).entrySet()) {
      var externalId = entry.getKey();
      var products = entry.getValue();
      if (products.stream()
          .anyMatch(
              product ->
                  supportsFinish(game, product, finish)
                      && product
                          .name()
                          .trim()
                          .toLowerCase(Locale.ROOT)
                          .contains(normalizedQuery))) {
        matches.add(externalId);
      }
    }
    return page(game, snapshot, matches, limit, continuation);
  }

  public FindCardAlternativesResponse findCardAlternatives(
      Game game, String externalId, String finish, int limit, @Nullable String continuation)
      throws ServiceException {
    var snapshot = reader.getSnapshot(game.id());
    var anchor = getProducts(game, snapshot, externalId);
    var groups =
        anchor.stream()
            .flatMap(product -> product.alternativeGroupIds().stream())
            .collect(Collectors.toSet());
    var matches = new ArrayList<String>();
    if (supportsFinish(game, anchor, finish)) {
      matches.add(externalId);
    }
    addAlternatives(game, snapshot, externalId, finish, groups, matches);
    var page = page(game, snapshot, matches, limit, continuation);
    return new FindCardAlternativesResponse(page.cards(), page.nextContinuation());
  }

  private Map<String, List<FetchTcgCard>> getFetchTcgCards(
      Game game, List<CatalogSnapshot.Product> products) {
    var mappings = new TreeMap<String, List<FetchTcgCard>>();
    for (var product : products) {
      for (var finish : game.finishes()) {
        var applicationFinish = finish.id();
        var snapshotFinish = getSnapshotFinish(game, product, applicationFinish);
        var card = product.fetchTcgCards().get(snapshotFinish);
        if (card != null) {
          mappings
              .computeIfAbsent(applicationFinish, ignored -> new ArrayList<>())
              .add(new FetchTcgCard(card.cardId(), card.setId()));
        }
      }
    }
    mappings.replaceAll(
        (finish, cards) ->
            cards.stream()
                .distinct()
                .sorted(
                    Comparator.comparing(FetchTcgCard::cardId).thenComparing(FetchTcgCard::setId))
                .toList());
    return Collections.unmodifiableMap(mappings);
  }

  private void addAlternatives(
      Game game,
      IndexedSnapshot snapshot,
      String anchorId,
      String finish,
      Set<String> alternativeGroups,
      List<String> matches) {
    for (var entry :
        Objects.requireNonNull(snapshot.productsBySource().get(game.externalSource())).entrySet()) {
      var externalId = entry.getKey();
      var products = entry.getValue();
      if (!externalId.equals(anchorId)
          && products.stream()
              .anyMatch(
                  product ->
                      supportsFinish(game, product, finish)
                          && product.alternativeGroupIds().stream()
                              .anyMatch(alternativeGroups::contains))) {
        matches.add(externalId);
      }
    }
  }

  private List<CatalogSnapshot.Product> getProducts(
      Game game, IndexedSnapshot snapshot, String externalId) throws NotFoundException {
    var products =
        Objects.requireNonNull(snapshot.productsBySource().get(game.externalSource()))
            .get(externalId);
    if (products == null) {
      throw new NotFoundException("card not found");
    }
    return products;
  }

  private boolean supportsFinish(Game game, List<CatalogSnapshot.Product> products, String finish) {
    return products.stream().anyMatch(product -> supportsFinish(game, product, finish));
  }

  private boolean supportsFinish(Game game, CatalogSnapshot.Product product, String finish) {
    return product.availableFinishes().contains(getSnapshotFinish(game, product, finish));
  }

  private String getSnapshotFinish(
      Game game, CatalogSnapshot.Product product, String applicationFinish) {
    if (product.availableFinishes().contains(applicationFinish)) {
      return applicationFinish;
    }
    var aliases = FINISH_ALIASES.get(game.id());
    return aliases == null
        ? applicationFinish
        : aliases.getOrDefault(applicationFinish, applicationFinish);
  }

  private Card toCard(
      Game game,
      IndexedSnapshot snapshot,
      String externalId,
      List<CatalogSnapshot.Product> products) {
    var product = products.getFirst();
    var set = Objects.requireNonNull(snapshot.setsById().get(product.setId()));
    var finishes =
        game.finishes().stream()
            .map(Finish::id)
            .filter(finish -> supportsFinish(game, products, finish))
            .toList();
    return new Card(
        game.id(),
        externalId,
        product.name(),
        set.setCode(),
        set.setName(),
        product.collectorNumber(),
        getImages(game, externalId, product),
        finishes);
  }

  private ImageUrls getImages(Game game, String externalId, CatalogSnapshot.Product product) {
    return switch (game.externalSource()) {
      case "scryfall" -> CatalogImageUrls.getScryfallImages(externalId);
      case "tcgplayer" -> CatalogImageUrls.getTcgPlayerImages(externalId);
      case "fetchtcg" -> CatalogImageUrls.getSnapshotImages(product.images());
      default ->
          throw new IllegalArgumentException(
              "unsupported external source: " + game.externalSource());
    };
  }

  private CatalogPrinting toPrinting(Card card) {
    return new CatalogPrinting(
        card.game(),
        card.externalId(),
        card.name(),
        card.setCode(),
        card.setName(),
        card.collectorNumber(),
        card.availableFinishes());
  }

  private SearchCardsResponse page(
      Game game,
      IndexedSnapshot snapshot,
      List<String> matches,
      int limit,
      @Nullable String continuation)
      throws BadRequestException {
    var offset = decodeContinuation(continuation);
    if (offset > 0 && offset >= matches.size()) {
      throw new BadRequestException("continuation position is invalid");
    }
    var end = Math.min(offset + limit, matches.size());
    var groups = Objects.requireNonNull(snapshot.productsBySource().get(game.externalSource()));
    var cards =
        matches.subList(offset, end).stream()
            .map(
                externalId ->
                    toCard(
                        game, snapshot, externalId, Objects.requireNonNull(groups.get(externalId))))
            .toList();
    return new SearchCardsResponse(cards, end < matches.size() ? encodeContinuation(end) : null);
  }

  private String encodeContinuation(int offset) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(Integer.toString(offset).getBytes(UTF_8));
  }

  private int decodeContinuation(@Nullable String continuation) throws BadRequestException {
    if (continuation == null) {
      return 0;
    }
    try {
      var offset = Integer.parseInt(new String(Base64.getUrlDecoder().decode(continuation), UTF_8));
      if (offset <= 0) {
        throw new BadRequestException("continuation is invalid");
      }
      return offset;
    } catch (IllegalArgumentException e) {
      throw new BadRequestException("continuation is invalid");
    }
  }
}
