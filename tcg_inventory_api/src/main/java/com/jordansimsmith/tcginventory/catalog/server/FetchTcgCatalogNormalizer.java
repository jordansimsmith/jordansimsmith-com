package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;

public class FetchTcgCatalogNormalizer {
  public CatalogSnapshot normalize(
      Game game,
      String snapshotId,
      Instant captureStartedAt,
      Instant createdAt,
      List<FindCatalogCardsResponse> pages) {
    var sets = new TreeMap<String, CatalogSnapshot.CardSet>();
    var products = new TreeMap<String, CatalogSnapshot.Product>();
    for (var page : pages) {
      addPage(game, page, sets, products);
    }
    return createSnapshot(game, snapshotId, captureStartedAt, createdAt, pages, sets, products);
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
    var set = new CatalogSnapshot.CardSet(source.id(), source.code(), source.name());
    var existing = sets.putIfAbsent(source.id(), set);
    if (existing != null && !existing.equals(set)) {
      throw new IllegalArgumentException("inconsistent FetchTCG set metadata: " + source.id());
    }
  }

  private CatalogSnapshot.Product normalizeProduct(Game game, CatalogCard card) {
    var finish = card.finishId();
    return new CatalogSnapshot.Product(
        card.id(),
        card.name(),
        game.language().code(),
        card.set().id(),
        card.collectorNumber(),
        List.of(finish),
        Map.of(finish, new CatalogSnapshot.FetchTcgCard(card.id(), card.set().id())),
        card.externalReferences(),
        List.of(getAlternativeGroupId(card.name())),
        normalizeImages(card));
  }

  private CatalogSnapshot.Images normalizeImages(CatalogCard card) {
    return new CatalogSnapshot.Images(
        normalizeImage(card.frontImageSmallUrl(), card.frontImageLargeUrl()),
        normalizeImage(card.backImageSmallUrl(), card.backImageLargeUrl()));
  }

  @Nullable
  private CatalogSnapshot.Image normalizeImage(
      @Nullable String smallUrl, @Nullable String largeUrl) {
    return smallUrl == null && largeUrl == null
        ? null
        : new CatalogSnapshot.Image(smallUrl, largeUrl);
  }

  private CatalogSnapshot createSnapshot(
      Game game,
      String snapshotId,
      Instant startedAt,
      Instant createdAt,
      List<FindCatalogCardsResponse> pages,
      Map<String, CatalogSnapshot.CardSet> sets,
      Map<String, CatalogSnapshot.Product> products) {
    var total = pages.getFirst().totalCards();
    if (products.size() != total) {
      throw new IllegalArgumentException(
          "incomplete FetchTCG catalog: expected " + total + ", got " + products.size());
    }
    var metadata =
        new CatalogSnapshot.SourceMetadata(
            pages.getFirst().cards().getFirst().gameId(),
            "/v1/advanced-search",
            pages.getFirst().pageSize(),
            pages.size(),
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
        List.copyOf(sets.values()),
        List.copyOf(products.values()));
  }
}
