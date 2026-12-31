package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.server.CatalogSnapshotStore.StoredSnapshot;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import com.jordansimsmith.time.Clock;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NullMarked
public class CatalogRefreshMessageHandler {
  private static final Logger LOGGER = LoggerFactory.getLogger(CatalogRefreshMessageHandler.class);
  private static final int PAGE_SIZE = 100;
  private static final int PAGES_PER_INVOCATION = 100;
  private static final DateTimeFormatter SNAPSHOT_ID_FORMAT =
      new DateTimeFormatterBuilder().appendInstant(9).toFormatter();

  private final FetchTcgService fetchTcg;
  private final GamesService games;
  private final FetchTcgCatalogNormalizer normalizer;
  private final CatalogSnapshotStore store;
  private final CatalogRepository repository;
  private final QueueClient<CatalogRefreshMessage> queue;
  private final Clock clock;

  public CatalogRefreshMessageHandler(
      FetchTcgService fetchTcg,
      GamesService games,
      FetchTcgCatalogNormalizer normalizer,
      CatalogSnapshotStore store,
      CatalogRepository repository,
      QueueClient<CatalogRefreshMessage> queue,
      Clock clock) {
    this.fetchTcg = fetchTcg;
    this.games = games;
    this.normalizer = normalizer;
    this.store = store;
    this.repository = repository;
    this.queue = queue;
    this.clock = clock;
  }

  public void handleMessage(RequestContext ctx, CatalogRefreshMessage message)
      throws IOException, ServiceException {
    if (message.schemaVersion() != 2) {
      throw new IllegalArgumentException(
          "unsupported catalog schema version: " + message.schemaVersion());
    }
    var scheduledAt = Instant.parse(message.scheduledAt());
    var snapshotId = SNAPSHOT_ID_FORMAT.format(scheduledAt);
    if (isPublished(message.game(), snapshotId)) {
      return;
    }
    var stored = store.getSnapshot(message.game(), snapshotId);
    var snapshot = stored == null ? null : stored.snapshot();
    if (snapshot == null
        || Objects.requireNonNull(snapshot.captureProgress()).nextContinuation() != null) {
      snapshot = captureBatch(ctx, message.game(), snapshotId, stored);
    }
    if (Objects.requireNonNull(snapshot.captureProgress()).nextContinuation() == null) {
      var item = store.publishSnapshot(snapshot, scheduledAt);
      logPublished(snapshot, item);
    } else {
      dispatchContinuation(message, snapshot);
    }
  }

  private boolean isPublished(String game, String snapshotId) {
    if (repository.getSnapshot(game, snapshotId, 2) == null) {
      return false;
    }
    LOGGER.info("catalog refresh outcome=skipped game={} snapshot_id={}", game, snapshotId);
    return true;
  }

  private CatalogSnapshot captureBatch(
      RequestContext ctx, String game, String snapshotId, @Nullable StoredSnapshot stored)
      throws IOException, ServiceException {
    var previous = stored == null ? null : stored.snapshot();
    var startedAt =
        previous == null ? clock.now() : Instant.ofEpochSecond(previous.captureStartedAt());
    var pages = capturePages(ctx, game, snapshotId, previous);
    var gameDetails = games.getGame(ctx, new GetGameRequest(game)).game();
    var snapshot =
        normalizer.normalize(gameDetails, snapshotId, startedAt, clock.now(), previous, pages);
    store.updateSnapshot(snapshot, stored == null ? null : stored.eTag());
    return snapshot;
  }

  private List<FindCatalogCardsResponse> capturePages(
      RequestContext ctx, String game, String snapshotId, @Nullable CatalogSnapshot previous)
      throws ServiceException {
    var pages = new ArrayList<FindCatalogCardsResponse>();
    var continuation =
        previous == null
            ? null
            : Objects.requireNonNull(previous.captureProgress()).nextContinuation();
    do {
      var page =
          fetchTcg.findCatalogCards(
              ctx, new FindCatalogCardsRequest(game, PAGE_SIZE, continuation));
      pages.add(page);
      continuation = page.nextContinuation();
      logProgress(game, snapshotId, page);
    } while (continuation != null && pages.size() < PAGES_PER_INVOCATION);
    return List.copyOf(pages);
  }

  private void dispatchContinuation(CatalogRefreshMessage message, CatalogSnapshot snapshot) {
    queue.send(
        message,
        "catalog_v2",
        message.game() + "#" + snapshot.snapshotId() + "#" + snapshot.sourceMetadata().pageCount());
  }

  private void logProgress(String game, String snapshotId, FindCatalogCardsResponse page) {
    LOGGER.info(
        "catalog capture game={} snapshot_id={} pages={}/{} products={}",
        game,
        snapshotId,
        page.pageNumber() + 1,
        page.totalPages(),
        page.totalCards());
  }

  private void logPublished(CatalogSnapshot snapshot, CatalogSnapshotItem item) {
    LOGGER.info(
        "catalog refresh outcome=published game={} snapshot_id={} artifact_key={}"
            + " products={} sets={} missing_images={} duration_seconds={}",
        snapshot.game(),
        snapshot.snapshotId(),
        item.getS3Key(),
        snapshot.products().size(),
        snapshot.sets().size(),
        snapshot.products().stream().filter(product -> product.images().front() == null).count(),
        clock.now().getEpochSecond() - snapshot.captureStartedAt());
  }
}
