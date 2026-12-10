package com.jordansimsmith.tcginventory.catalog.server;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FetchTcgCatalogRefreshMessageHandler {
  private static final Logger LOGGER =
      LoggerFactory.getLogger(FetchTcgCatalogRefreshMessageHandler.class);
  private static final int PAGE_SIZE = 100;

  private final FetchTcgService fetchTcg;
  private final GamesService games;
  private final FetchTcgCatalogNormalizer normalizer;
  private final CatalogSnapshotStore store;
  private final CatalogRepository repository;
  private final Clock clock;
  private final UlidGenerator ulidGenerator;

  public FetchTcgCatalogRefreshMessageHandler(
      FetchTcgService fetchTcg,
      GamesService games,
      FetchTcgCatalogNormalizer normalizer,
      CatalogSnapshotStore store,
      CatalogRepository repository,
      Clock clock,
      UlidGenerator ulidGenerator) {
    this.fetchTcg = fetchTcg;
    this.games = games;
    this.normalizer = normalizer;
    this.store = store;
    this.repository = repository;
    this.clock = clock;
    this.ulidGenerator = ulidGenerator;
  }

  public void handleMessage(RequestContext ctx, CatalogRefreshMessage message)
      throws IOException, ServiceException {
    var scheduledAt = Instant.parse(message.scheduledAt());
    var latest = repository.getLatestSnapshot(message.game(), 2);
    if (latest != null
        && latest.getScheduledAt().getEpochSecond() >= scheduledAt.getEpochSecond()) {
      LOGGER.info(
          "catalog refresh outcome=skipped game={} scheduled_at={} latest_snapshot_id={}",
          message.game(),
          scheduledAt,
          latest.getSnapshotId());
      return;
    }
    var snapshot = captureSnapshot(ctx, message.game(), ulidGenerator.generate());
    var item = store.createSnapshot(snapshot, scheduledAt);
    logPublished(snapshot, item);
  }

  private CatalogSnapshot captureSnapshot(RequestContext ctx, String game, String snapshotId)
      throws ServiceException {
    var startedAt = clock.now();
    var pages = capturePages(ctx, game, snapshotId);
    verifyCapture(ctx, game, pages.getFirst());
    var gameDetails = games.getGame(ctx, new GetGameRequest(game)).game();
    return normalizer.normalize(gameDetails, snapshotId, startedAt, clock.now(), pages);
  }

  private List<FindCatalogCardsResponse> capturePages(
      RequestContext ctx, String game, String snapshotId) throws ServiceException {
    var pages = new ArrayList<FindCatalogCardsResponse>();
    String continuation = null;
    do {
      var page =
          fetchTcg.findCatalogCards(
              ctx, new FindCatalogCardsRequest(game, PAGE_SIZE, continuation));
      if (!pages.isEmpty()) {
        verifyTotals(pages.getFirst(), page);
      }
      pages.add(page);
      continuation = page.nextContinuation();
      logProgress(game, snapshotId, page);
    } while (continuation != null);
    return List.copyOf(pages);
  }

  private void verifyTotals(FindCatalogCardsResponse firstPage, FindCatalogCardsResponse page) {
    if (firstPage.totalPages() != page.totalPages()
        || firstPage.totalCards() != page.totalCards()) {
      throw new IllegalStateException("FetchTCG totals changed during capture");
    }
  }

  private void verifyCapture(RequestContext ctx, String game, FindCatalogCardsResponse firstPage)
      throws ServiceException {
    var current =
        fetchTcg.findCatalogCards(ctx, new FindCatalogCardsRequest(game, PAGE_SIZE, null));
    verifyTotals(firstPage, current);
    if (!getProductIds(current).equals(getProductIds(firstPage))) {
      throw new IllegalStateException("FetchTCG changed before publication");
    }
  }

  private TreeSet<String> getProductIds(FindCatalogCardsResponse page) {
    return new TreeSet<>(page.cards().stream().map(CatalogCard::id).toList());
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
