package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.time.Clock;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.core.exception.SdkException;

@NullMarked
public class CatalogSnapshotReader {
  public record IndexedSnapshot(
      CatalogSnapshot snapshot,
      Map<String, CatalogSnapshot.CardSet> setsById,
      Map<String, CatalogSnapshot.Product> productsById,
      Map<String, Map<String, List<CatalogSnapshot.Product>>> productsBySource) {}

  private record CacheEntry(String snapshotId, Instant checkedAt, IndexedSnapshot snapshot) {}

  private static final Duration REGISTRY_CHECK_INTERVAL = Duration.ofMinutes(5);
  private static final String UNAVAILABLE = "catalog is temporarily unavailable";

  private final CatalogRepository repository;
  private final CatalogSnapshotStore store;
  private final Clock clock;
  private final Map<String, CacheEntry> cacheByGame = new HashMap<>();

  public CatalogSnapshotReader(
      CatalogRepository repository, CatalogSnapshotStore store, Clock clock) {
    this.repository = repository;
    this.store = store;
    this.clock = clock;
  }

  public synchronized IndexedSnapshot getSnapshot(String game) throws ServiceUnavailableException {
    var cached = cacheByGame.get(game);
    var now = clock.now();
    if (cached != null && now.isBefore(cached.checkedAt().plus(REGISTRY_CHECK_INTERVAL))) {
      return cached.snapshot();
    }

    try {
      var latest = repository.getLatestSnapshot(game, 2);
      if (latest == null) {
        throw new ServiceUnavailableException(UNAVAILABLE);
      }
      var snapshotId = latest.getSnapshotId();
      var s3Key = latest.getS3Key();
      if (snapshotId == null || snapshotId.isBlank() || s3Key == null || s3Key.isBlank()) {
        throw new ServiceUnavailableException(UNAVAILABLE);
      }
      if (cached != null && snapshotId.equals(cached.snapshotId())) {
        cacheByGame.put(game, new CacheEntry(cached.snapshotId(), clock.now(), cached.snapshot()));
        return cached.snapshot();
      }

      var snapshot = store.getPublishedSnapshot(latest);
      var indexed = index(snapshot);
      cacheByGame.put(game, new CacheEntry(snapshotId, clock.now(), indexed));
      return indexed;
    } catch (IOException | SdkException | IllegalArgumentException e) {
      throw new ServiceUnavailableException(UNAVAILABLE, e);
    }
  }

  private IndexedSnapshot index(CatalogSnapshot snapshot) {
    var setsById =
        snapshot.sets().stream()
            .collect(Collectors.toUnmodifiableMap(CatalogSnapshot.CardSet::setId, set -> set));
    var productsById =
        snapshot.products().stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    CatalogSnapshot.Product::externalId, product -> product));
    return new IndexedSnapshot(snapshot, setsById, productsById, indexSources(snapshot.products()));
  }

  private Map<String, Map<String, List<CatalogSnapshot.Product>>> indexSources(
      List<CatalogSnapshot.Product> source) {
    var products =
        source.stream().sorted(Comparator.comparing(CatalogSnapshot.Product::externalId)).toList();
    var direct = new TreeMap<String, List<CatalogSnapshot.Product>>();
    products.forEach(product -> direct.put(product.externalId(), List.of(product)));
    return Map.of(
        "fetchtcg", Collections.unmodifiableMap(direct),
        "scryfall", indexReference(products, "scryfallId"),
        "tcgplayer", indexReference(products, "tcgId"));
  }

  private Map<String, List<CatalogSnapshot.Product>> indexReference(
      List<CatalogSnapshot.Product> products, String reference) {
    var groups = new TreeMap<String, List<CatalogSnapshot.Product>>();
    for (var product : products) {
      var externalId = product.externalReferences().get(reference);
      if (externalId != null) {
        groups.computeIfAbsent(externalId, ignored -> new ArrayList<>()).add(product);
      }
    }
    groups.replaceAll((externalId, group) -> List.copyOf(group));
    return Collections.unmodifiableMap(groups);
  }
}
