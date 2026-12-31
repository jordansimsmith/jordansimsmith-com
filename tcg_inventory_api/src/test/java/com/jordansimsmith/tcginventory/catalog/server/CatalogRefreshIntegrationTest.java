package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.TcgInventoryTestFactory;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FakeFetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Testcontainers
@NullMarked
public class CatalogRefreshIntegrationTest {
  private static final String BUCKET = "api.tcg-inventory.jordansimsmith.com";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();
  @Container private static final S3Container s3Container = new S3Container();
  private final RequestContext ctx = new RequestContext("catalog-worker");
  private final CatalogRefreshMessage message =
      new CatalogRefreshMessage("pokemon_cn", "2026-12-10T23:00:00Z", 2);
  private TcgInventoryTestFactory factory;
  private FakeFetchTcgService fetchTcg;
  private CatalogRepository repository;
  private CatalogSnapshotStore store;
  private CatalogRefreshMessageHandler handler;

  @BeforeAll
  static void setUpBeforeClass() {
    var factory =
        TcgInventoryTestFactory.create(dynamoDbContainer.getEndpoint(), s3Container.getEndpoint());
    DynamoDbUtils.createTable(factory.dynamoDbClient(), factory.tableDefinition());
    factory.s3Client().createBucket(request -> request.bucket(BUCKET));
  }

  @BeforeEach
  void setUp() {
    factory =
        TcgInventoryTestFactory.create(dynamoDbContainer.getEndpoint(), s3Container.getEndpoint());
    DynamoDbUtils.reset(factory.dynamoDbClient());
    factory
        .s3Client()
        .listObjectsV2(request -> request.bucket(BUCKET))
        .contents()
        .forEach(
            object ->
                factory
                    .s3Client()
                    .deleteObject(request -> request.bucket(BUCKET).key(object.key())));
    factory.fakeClock().setTime(Instant.parse(message.scheduledAt()));
    fetchTcg = factory.fakeFetchTcgService();
    var table =
        factory
            .dynamoDbEnhancedClient()
            .table(
                factory.tableDefinition().tableName(),
                TableSchema.fromBean(CatalogSnapshotItem.class));
    repository = new CatalogRepository(table, factory.dynamoDbClient());
    store =
        new CatalogSnapshotStore(
            factory.s3Client(),
            BUCKET,
            repository,
            new CatalogSnapshotCodec(factory.objectMapper()));
    handler = factory.catalogRefreshMessageHandler();
    for (var offset = 0; offset < 21; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 2001));
    }
  }

  @Test
  void handleMessageShouldPublishRiftboundCatalogWithTcgPlayerIdentitiesAndFinishes()
      throws Exception {
    // arrange
    var set = new CatalogCard.CatalogSet("4370", null, "Origins");
    var cards = new ArrayList<CatalogCard>();
    for (var finish : List.of("normal", "foil")) {
      cards.add(
          new CatalogCard(
              "rift_o-001:298_C_standard_" + finish,
              "Blazing Scorcher",
              "rift",
              set,
              "001/298",
              finish,
              new CatalogCard.PrintVersion("standard", "standard"),
              null,
              null,
              null,
              null,
              Map.of("tcgId", "652771"),
              null));
    }
    cards.add(
        new CatalogCard(
            "rift_o-027a:298_AA_AA_normal",
            "Darius - Trifarian (Alternate Art)",
            "rift",
            set,
            "027a/298",
            "foil",
            new CatalogCard.PrintVersion("AA", "AA"),
            null,
            null,
            null,
            null,
            Map.of("tcgId", "652799"),
            null));
    fetchTcg.seedCatalogPage(
        "riftbound", null, new FindCatalogCardsResponse(cards, 0, 100, 1, 3, null));
    var refresh = new CatalogRefreshMessage("riftbound", message.scheduledAt(), 2);

    // act
    handler.handleMessage(ctx, refresh);
    var item = Objects.requireNonNull(repository.getLatestSnapshot("riftbound", 2));
    var snapshot = store.getPublishedSnapshot(item);
    var regular = factory.catalogService().getCard(ctx, new GetCardRequest("riftbound", "652771"));
    var alternate =
        factory.catalogService().getCard(ctx, new GetCardRequest("riftbound", "652799"));

    // assert
    assertThat(fetchTcg.getCatalogRequests())
        .containsExactly(new FindCatalogCardsRequest("riftbound", 100, null));
    assertThat(item.getPk()).isEqualTo("CATALOG#v2#riftbound");
    assertThat(snapshot.sourceMetadata().gameId()).isEqualTo("rift");
    assertThat(snapshot.products()).hasSize(3);
    assertThat(regular.card().game()).isEqualTo("riftbound");
    assertThat(regular.card().externalId()).isEqualTo("652771");
    assertThat(regular.card().setCode()).isNull();
    assertThat(regular.card().availableFinishes()).containsExactly("normal", "foil");
    assertThat(regular.card().imageUrls().normal())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/652771_in_1000x1000.jpg");
    assertThat(regular.fetchTcgCards())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "normal", List.of(new FetchTcgCard("rift_o-001:298_C_standard_normal", "4370")),
                "foil", List.of(new FetchTcgCard("rift_o-001:298_C_standard_foil", "4370"))));
    assertThat(alternate.card().externalId()).isEqualTo("652799");
    assertThat(alternate.card().name()).isEqualTo("Darius - Trifarian (Alternate Art)");
    assertThat(alternate.card().collectorNumber()).isEqualTo("027a/298");
    assertThat(alternate.card().availableFinishes()).containsExactly("foil");
    assertThat(alternate.fetchTcgCards())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of("foil", List.of(new FetchTcgCard("rift_o-027a:298_AA_AA_normal", "4370"))));
  }

  @Test
  void handleMessageShouldRejectUnsupportedSchemaVersion() {
    // arrange
    var unsupportedMessage = new CatalogRefreshMessage("pokemon_cn", message.scheduledAt(), 1);

    // act / assert
    assertThatThrownBy(() -> handler.handleMessage(ctx, unsupportedMessage))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("unsupported catalog schema version: 1");
  }

  @Test
  void handleMessageShouldCaptureAllPagesAndPublishOnceThroughExistingRegistry() throws Exception {
    // act
    handler.handleMessage(ctx, message);
    var item = Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2));
    var artifact =
        factory
            .s3Client()
            .getObjectAsBytes(request -> request.bucket(BUCKET).key(item.getS3Key()))
            .asByteArray();
    var snapshot = new CatalogSnapshotCodec(factory.objectMapper()).decodeGzip(artifact);
    handler.handleMessage(ctx, message);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);
    assertThat(fetchTcg.getCatalogRequests().subList(19, 21))
        .extracting(FindCatalogCardsRequest::continuation)
        .containsExactly(continuation(19), continuation(20));
    assertThat(fetchTcg.getCatalogRequests())
        .allSatisfy(
            request -> {
              assertThat(request.gameId()).isEqualTo("pokemon_cn");
              assertThat(request.limit()).isEqualTo(100);
            });
    assertThat(snapshot.products()).hasSize(2001);
    assertThat(snapshot.products())
        .allSatisfy(
            product -> {
              assertThat(product.name()).isEqualTo("Bulbasaur (Master Ball Pattern)");
              assertThat(product.images().back()).isNull();
              assertThat(product.alternativeGroupIds()).containsExactly("catalog:name:Bulbasaur");
            });
    assertThat(snapshot.snapshotId()).isEqualTo("2026-12-10T23:00:00.000000000Z");
    assertThat(Objects.requireNonNull(item.getSnapshotId())).isEqualTo(snapshot.snapshotId());
    assertThat(item.getPk()).isEqualTo("CATALOG#v2#pokemon_cn");
    assertThat(item.getSchemaVersion()).isEqualTo(2);
    assertThat(item.getS3Key())
        .isEqualTo(
            "catalogs/v2/pokemon_cn/snapshots/" + snapshot.snapshotId() + "/snapshot.json.gz");
    assertThat(item.getScheduledAt()).isEqualTo(Instant.parse(message.scheduledAt()));
    assertThat(item.getChecksumSha256())
        .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(artifact)));
    assertThat(factory.s3Client().listObjectsV2(request -> request.bucket(BUCKET)).contents())
        .extracting(object -> object.key())
        .containsExactly(
            "catalogs/v2/pokemon_cn/snapshots/" + snapshot.snapshotId() + "/snapshot.json.gz");
  }

  @Test
  void handleMessageShouldSkipDuplicateDeliveryWithSubsecondScheduledTime()
      throws IOException, ServiceException {
    // arrange
    var preciseMessage =
        new CatalogRefreshMessage("pokemon_cn", "2026-12-10T23:00:00.123456789Z", 2);

    // act
    handler.handleMessage(ctx, preciseMessage);
    handler.handleMessage(ctx, preciseMessage);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);
    assertThat(
            Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2)).getScheduledAt())
        .isEqualTo(Instant.parse("2026-12-10T23:00:00Z"));
    assertThat(
            Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2)).getSnapshotId())
        .isEqualTo("2026-12-10T23:00:00.123456789Z");
  }

  @Test
  void handleMessageShouldPublishOlderDeliveryAfterNewerSnapshotIsPublished()
      throws IOException, ServiceException {
    // arrange
    handler.handleMessage(ctx, message);
    var olderMessage = new CatalogRefreshMessage("pokemon_cn", "2026-12-09T23:00:00Z", 2);

    // act
    handler.handleMessage(ctx, olderMessage);
    handler.handleMessage(ctx, olderMessage);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(42);
    assertThat(
            Objects.requireNonNull(
                    repository.getSnapshot("pokemon_cn", "2026-12-09T23:00:00.000000000Z", 2))
                .getScheduledAt())
        .isEqualTo(Instant.parse(olderMessage.scheduledAt()));
    assertThat(
            Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2)).getScheduledAt())
        .isEqualTo(Instant.parse(message.scheduledAt()));
  }

  @Test
  void handleMessageShouldPublishCapturedProductsWhenProviderTotalChanges() throws Exception {
    // arrange
    fetchTcg.seedCatalogPage("pokemon_cn", continuation(20), page(20, 2020));

    // act
    handler.handleMessage(ctx, message);
    handler.handleMessage(ctx, message);
    var item = Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2));
    var snapshot =
        Objects.requireNonNull(
                store.getSnapshot("pokemon_cn", Objects.requireNonNull(item.getSnapshotId())))
            .snapshot();

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);
    assertThat(snapshot.products()).hasSize(2020);
    assertThat(snapshot.sourceMetadata().productCount()).isEqualTo(2020);
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).totalProducts()).isEqualTo(2001);
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).nextContinuation()).isNull();
  }

  @Test
  void handleMessageShouldCheckpointBatchesInOneObjectAndPublishOnlyWhenComplete()
      throws Exception {
    // arrange
    for (var offset = 0; offset < 201; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 20001));
    }

    // act
    handler.handleMessage(ctx, message);
    var objects = factory.s3Client().listObjectsV2(request -> request.bucket(BUCKET)).contents();
    var key = objects.getFirst().key();
    var first =
        new CatalogSnapshotCodec(factory.objectMapper())
            .decodeGzip(
                factory
                    .s3Client()
                    .getObjectAsBytes(request -> request.bucket(BUCKET).key(key))
                    .asByteArray());
    var firstStored = Objects.requireNonNull(store.getSnapshot("pokemon_cn", first.snapshotId()));
    var firstContinuation = factory.fakeCatalogQueue().getMessages().getFirst();

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(100);
    assertThat(objects).hasSize(1);
    assertThat(first.products()).hasSize(10000);
    assertThat(first.sourceMetadata().pageCount()).isEqualTo(100);
    assertThat(Objects.requireNonNull(first.captureProgress()).nextContinuation())
        .isEqualTo(continuation(100));
    assertThat(Objects.requireNonNull(first.captureProgress()).totalProducts()).isEqualTo(20001);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNull();
    assertThat(factory.fakeCatalogQueue().getSends().getFirst().messageGroupId())
        .isEqualTo("catalog_v2");
    assertThat(factory.fakeCatalogQueue().getSends().getFirst().messageDeduplicationId())
        .isEqualTo("pokemon_cn#" + first.snapshotId() + "#100");

    // act
    factory.fakeClock().setTime(factory.clock().now().plusSeconds(300));
    handler.handleMessage(ctx, firstContinuation);
    var secondContinuation = factory.fakeCatalogQueue().getMessages().getLast();
    var second = Objects.requireNonNull(store.getSnapshot("pokemon_cn", first.snapshotId()));

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(200);
    assertThat(second.snapshot().products()).hasSize(20000);
    assertThat(second.snapshot().captureStartedAt()).isEqualTo(first.captureStartedAt());
    assertThat(factory.fakeCatalogQueue().getSends().getLast().messageDeduplicationId())
        .isEqualTo("pokemon_cn#" + first.snapshotId() + "#200");
    assertThatThrownBy(() -> store.updateSnapshot(first, null)).isInstanceOf(S3Exception.class);
    assertThatThrownBy(() -> store.updateSnapshot(first, firstStored.eTag()))
        .isInstanceOfSatisfying(
            S3Exception.class, error -> assertThat(error.statusCode()).isEqualTo(412));
    assertThat(Objects.requireNonNull(store.getSnapshot("pokemon_cn", first.snapshotId())).eTag())
        .isEqualTo(second.eTag());

    // act
    handler.handleMessage(ctx, message);
    handler.handleMessage(ctx, secondContinuation);
    var item = Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2));
    var completed = Objects.requireNonNull(store.getSnapshot("pokemon_cn", first.snapshotId()));
    var artifact =
        factory
            .s3Client()
            .getObjectAsBytes(request -> request.bucket(BUCKET).key(key))
            .asByteArray();
    handler.handleMessage(ctx, firstContinuation);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(201);
    assertThat(completed.snapshot().products()).hasSize(20001);
    assertThat(completed.snapshot().sourceMetadata().pageCount()).isEqualTo(201);
    assertThat(Objects.requireNonNull(completed.snapshot().captureProgress()).nextContinuation())
        .isNull();
    assertThat(completed.snapshot().snapshotId()).isEqualTo(first.snapshotId());
    assertThat(item.getS3Key()).isEqualTo(key);
    assertThat(item.getChecksumSha256())
        .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(artifact)));
    assertThat(factory.s3Client().listObjectsV2(request -> request.bucket(BUCKET)).contents())
        .extracting(object -> object.key())
        .containsExactly(key);
    assertThat(Objects.requireNonNull(store.getSnapshot("pokemon_cn", first.snapshotId())).eTag())
        .isEqualTo(completed.eTag());
  }

  @Test
  void handleMessageShouldResumeSavedCheckpointWhenContinuationDispatchFails() throws Exception {
    // arrange
    for (var offset = 0; offset < 201; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 20001));
    }
    var queue = spy(factory.fakeCatalogQueue());
    doThrow(new IllegalStateException("queue unavailable"))
        .doCallRealMethod()
        .when(queue)
        .send(any(), anyString(), anyString());
    var retryingHandler =
        new CatalogRefreshMessageHandler(
            fetchTcg,
            factory.gamesService(),
            new FetchTcgCatalogNormalizer(),
            store,
            repository,
            queue,
            factory.clock());

    // act / assert
    assertThatThrownBy(() -> retryingHandler.handleMessage(ctx, message))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("queue unavailable");
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNull();
    assertThat(fetchTcg.getCatalogRequests()).hasSize(100);

    // act
    retryingHandler.handleMessage(ctx, message);
    var continuationMessage = queue.getMessages().getFirst();

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(200);
    assertThat(continuationMessage).isEqualTo(message);

    // act
    retryingHandler.handleMessage(ctx, continuationMessage);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(201);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNotNull();
  }

  @Test
  void handleMessageShouldPublishSavedFinalSnapshotWhenRegistryWriteFails() throws Exception {
    // arrange
    var retryingStore = spy(store);
    doThrow(new IllegalStateException("registry unavailable"))
        .doCallRealMethod()
        .when(retryingStore)
        .publishSnapshot(any(), any());
    var retryingHandler =
        new CatalogRefreshMessageHandler(
            fetchTcg,
            factory.gamesService(),
            new FetchTcgCatalogNormalizer(),
            retryingStore,
            repository,
            factory.fakeCatalogQueue(),
            factory.clock());

    // act / assert
    assertThatThrownBy(() -> retryingHandler.handleMessage(ctx, message))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("registry unavailable");
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNull();
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);

    // act
    retryingHandler.handleMessage(ctx, message);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNotNull();
  }

  @Test
  void handleMessageShouldPublishWhenProviderTotalChangesBetweenBatches() throws Exception {
    // arrange
    for (var offset = 0; offset < 101; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 10001));
    }
    handler.handleMessage(ctx, message);
    var continuationMessage = factory.fakeCatalogQueue().getMessages().getFirst();
    var key =
        factory
            .s3Client()
            .listObjectsV2(request -> request.bucket(BUCKET))
            .contents()
            .getFirst()
            .key();
    fetchTcg.seedCatalogPage("pokemon_cn", continuation(100), page(100, 10002));

    // act
    handler.handleMessage(ctx, continuationMessage);
    var item = Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2));
    var snapshot =
        Objects.requireNonNull(
                store.getSnapshot("pokemon_cn", Objects.requireNonNull(item.getSnapshotId())))
            .snapshot();

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(101);
    assertThat(item.getS3Key()).isEqualTo(key);
    assertThat(snapshot.products()).hasSize(10002);
    assertThat(snapshot.sourceMetadata().productCount()).isEqualTo(10002);
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).totalProducts()).isEqualTo(10001);
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).nextContinuation()).isNull();
  }

  @Test
  void handleMessageShouldPublishActualCountWhenFinalPageIsEmpty() throws Exception {
    // arrange
    for (var offset = 0; offset < 100; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 10001));
    }
    fetchTcg.seedCatalogPage(
        "pokemon_cn",
        continuation(100),
        new FindCatalogCardsResponse(List.of(), 100, 100, 101, 10001, null));
    handler.handleMessage(ctx, message);

    // act
    handler.handleMessage(ctx, factory.fakeCatalogQueue().getMessages().getFirst());
    var item = Objects.requireNonNull(repository.getLatestSnapshot("pokemon_cn", 2));
    var snapshot =
        Objects.requireNonNull(
                store.getSnapshot("pokemon_cn", Objects.requireNonNull(item.getSnapshotId())))
            .snapshot();

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(101);
    assertThat(snapshot.products()).hasSize(10000);
    assertThat(snapshot.sourceMetadata().productCount()).isEqualTo(10000);
    assertThat(snapshot.sourceMetadata().gameId()).isEqualTo("pkcn");
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).totalProducts()).isEqualTo(10001);
    assertThat(Objects.requireNonNull(snapshot.captureProgress()).nextContinuation()).isNull();
  }

  @Test
  void handleMessageShouldAllowIntermediateProviderCountChanges() throws Exception {
    // arrange
    fetchTcg.seedCatalogPage("pokemon_cn", continuation(10), page(10, 2002));

    // act
    handler.handleMessage(ctx, message);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(21);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNotNull();
  }

  private @Nullable String continuation(int offset) {
    return offset == 0 ? null : "opaque-page-" + offset;
  }

  private FindCatalogCardsResponse page(int offset, int total) {
    var pages = (total + 99) / 100;
    var cards = new ArrayList<CatalogCard>();
    for (var index = 0; index < Math.min(100, total - offset * 100); index++) {
      var id = "pkcn:" + (offset * 100 + index);
      cards.add(
          new CatalogCard(
              id,
              "Bulbasaur",
              "pkcn",
              new CatalogCard.CatalogSet("5548", null, "Collect 151"),
              "001/151",
              "holofoil",
              new CatalogCard.PrintVersion("MBP", "MBP"),
              null,
              "https://images.example/" + id + ".png",
              null,
              null,
              Map.of(),
              255647));
    }
    return new FindCatalogCardsResponse(
        cards, offset, 100, pages, total, offset == pages - 1 ? null : continuation(offset + 1));
  }
}
