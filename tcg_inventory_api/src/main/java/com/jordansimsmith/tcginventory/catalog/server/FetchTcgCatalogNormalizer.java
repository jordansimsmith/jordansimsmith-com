package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.tcginventory.catalog.server.CatalogSnapshot.Image;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NullMarked
public class FetchTcgCatalogNormalizer {
  private static final Logger LOGGER = LoggerFactory.getLogger(FetchTcgCatalogNormalizer.class);

  public CatalogSnapshot normalize(
      Game game,
      String snapshotId,
      Instant captureStartedAt,
      Instant createdAt,
      @Nullable CatalogSnapshot previous,
      List<FindCatalogCardsResponse> pages) {
    var sets = new TreeMap<String, CatalogSnapshot.CardSet>();
    var products = new TreeMap<String, CatalogSnapshot.Product>();
    if (previous != null) {
      previous.sets().forEach(set -> sets.put(set.setId(), set));
      previous.products().forEach(product -> products.put(product.externalId(), product));
    }
    for (var page : pages) {
      addPage(game, page, sets, products);
    }
    return createSnapshot(
        game, snapshotId, captureStartedAt, createdAt, previous, pages, sets, products);
  }

  public static String getAlternativeGroupId(String name) {
    var normalized = name.split(" - |\\(", 2)[0].trim();
    return "catalog:name:" + normalized;
  }

  private void addPage(
      Game game,
      FindCatalogCardsResponse page,
      Map<String, CatalogSnapshot.CardSet> sets,
      Map<String, CatalogSnapshot.Product> products) {
    for (var card : page.cards()) {
      addSet(card.set(), sets);
      var product = normalizeProduct(game, card);
      if (products.putIfAbsent(product.externalId(), product) != null) {
        throw new IllegalArgumentException("duplicate FetchTCG product: " + product.externalId());
      }
    }
  }

  private void addSet(CatalogCard.CatalogSet source, Map<String, CatalogSnapshot.CardSet> sets) {
    sets.put(source.id(), new CatalogSnapshot.CardSet(source.id(), source.code(), source.name()));
  }

  private CatalogSnapshot.Product normalizeProduct(Game game, CatalogCard card) {
    var finish = card.finishId();
    return new CatalogSnapshot.Product(
        card.id(),
        normalizeName(card),
        game.language().code(),
        card.set().id(),
        card.collectorNumber(),
        List.of(finish),
        Map.of(finish, new CatalogSnapshot.FetchTcgCard(card.id(), card.set().id())),
        card.externalReferences(),
        List.of(getAlternativeGroupId(card.name())),
        normalizeImages(card));
  }

  private String normalizeName(CatalogCard card) {
    var version = card.printVersion();
    if (version == null) {
      return card.name();
    }
    var label =
        switch (version.code()) {
          case "MBP" -> "Master Ball Pattern";
          case "PBP" -> "Poke Ball Pattern";
          case "RH" -> "Reverse Holo";
          case "JBP" -> "Jumbo Pack";
          case "SLP" -> "Slim Pack";
          case "MH" -> "Mirror Holo";
          default -> null;
        };
    if (label == null || card.name().contains(label)) {
      return card.name();
    }
    return card.name() + " (" + label + ")";
  }

  private CatalogSnapshot.Images normalizeImages(CatalogCard card) {
    return new CatalogSnapshot.Images(
        normalizeImage(card.frontImageSmallUrl(), card.frontImageLargeUrl()),
        normalizeImage(card.backImageSmallUrl(), card.backImageLargeUrl()));
  }

  @Nullable
  private Image normalizeImage(@Nullable String smallUrl, @Nullable String largeUrl) {
    return smallUrl == null && largeUrl == null ? null : new Image(smallUrl, largeUrl);
  }

  private CatalogSnapshot createSnapshot(
      Game game,
      String snapshotId,
      Instant startedAt,
      Instant createdAt,
      @Nullable CatalogSnapshot previous,
      List<FindCatalogCardsResponse> pages,
      Map<String, CatalogSnapshot.CardSet> sets,
      Map<String, CatalogSnapshot.Product> products) {
    var total =
        previous == null
            ? pages.getFirst().totalCards()
            : Objects.requireNonNull(previous.captureProgress()).totalProducts();
    var nextContinuation = pages.getLast().nextContinuation();
    if (nextContinuation == null) {
      warnIfProductCountsDiffer(game.id(), snapshotId, total, products.size(), pages.getLast());
    }
    var metadata =
        new CatalogSnapshot.SourceMetadata(
            previous == null
                ? pages.getFirst().cards().getFirst().gameId()
                : previous.sourceMetadata().gameId(),
            "/v1/advanced-search",
            pages.getFirst().pageSize(),
            (previous == null ? 0 : previous.sourceMetadata().pageCount()) + pages.size(),
            products.size(),
            sets.size());
    return new CatalogSnapshot(
        2,
        game.id(),
        "fetchtcg",
        "fetchtcg",
        snapshotId,
        startedAt.getEpochSecond(),
        createdAt.getEpochSecond(),
        metadata,
        new CatalogSnapshot.CaptureProgress(nextContinuation, total),
        List.copyOf(sets.values()),
        List.copyOf(products.values()));
  }

  private void warnIfProductCountsDiffer(
      String game,
      String snapshotId,
      int initialTotal,
      int productCount,
      FindCatalogCardsResponse lastPage) {
    if (lastPage.totalCards() != initialTotal || productCount != initialTotal) {
      LOGGER.warn(
          "catalog capture counts changed game={} snapshot_id={} initial_total={} final_total={}"
              + " captured_total={}",
          game,
          snapshotId,
          initialTotal,
          lastPage.totalCards(),
          productCount);
    }
  }
}
