package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.TcgInventoryTestFactory;
import com.jordansimsmith.tcginventory.fetchtcg.client.CatalogCard;
import com.jordansimsmith.tcginventory.fetchtcg.client.FakeFetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Testcontainers
public class FetchTcgCatalogRefreshIntegrationTest {
  private static final String BUCKET = "api.tcg-inventory.jordansimsmith.com";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();
  @Container private static final S3Container s3Container = new S3Container();
  private final RequestContext ctx = new RequestContext("catalog-worker");
  private final CatalogRefreshMessage message =
      new CatalogRefreshMessage("pokemon_cn", "2026-12-10T23:00:00Z", 2);
  private TcgInventoryTestFactory factory;
  private FakeFetchTcgService fetchTcg;
  private CatalogRepository repository;
  private FetchTcgCatalogRefreshMessageHandler handler;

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
    handler = factory.fetchTcgCatalogRefreshMessageHandler();
    for (var offset = 0; offset < 21; offset++) {
      fetchTcg.seedCatalogPage("pokemon_cn", continuation(offset), page(offset, 2001));
    }
  }

  @Test
  void handleMessageShouldCaptureAllPagesAndPublishOnceThroughExistingRegistry() throws Exception {
    // act
    handler.handleMessage(ctx, message);
    var item = repository.getLatestSnapshot("pokemon_cn", 2);
    var artifact =
        factory
            .s3Client()
            .getObjectAsBytes(request -> request.bucket(BUCKET).key(item.getS3Key()))
            .asByteArray();
    var snapshot = new CatalogSnapshotCodec(factory.objectMapper()).decodeGzip(artifact);
    handler.handleMessage(ctx, message);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(22);
    assertThat(fetchTcg.getCatalogRequests().subList(19, 22))
        .extracting(FindCatalogCardsRequest::continuation)
        .containsExactly(continuation(19), continuation(20), null);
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
              assertThat(product.name()).isEqualTo("Bulbasaur");
              assertThat(product.images().back()).isNull();
              assertThat(product.alternativeGroupIds()).containsExactly("catalog:name:Bulbasaur");
            });
    assertThat(snapshot.snapshotId()).isEqualTo("FAKE_ULID_0000000001");
    assertThat(item.getSnapshotId()).isEqualTo(snapshot.snapshotId());
    assertThat(item.getPk()).isEqualTo("CATALOG#v2#pokemon_cn");
    assertThat(item.getSchemaVersion()).isEqualTo(2);
    assertThat(item.getS3Key())
        .isEqualTo("catalogs/v2/pokemon_cn/snapshots/FAKE_ULID_0000000001/snapshot.json.gz");
    assertThat(item.getScheduledAt()).isEqualTo(Instant.parse(message.scheduledAt()));
    assertThat(item.getSourceUpdatedAt()).isNull();
    assertThat(item.getChecksumSha256())
        .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(artifact)));
    assertThat(factory.s3Client().listObjectsV2(request -> request.bucket(BUCKET)).contents())
        .extracting(object -> object.key())
        .containsExactly("catalogs/v2/pokemon_cn/snapshots/FAKE_ULID_0000000001/snapshot.json.gz");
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
    assertThat(fetchTcg.getCatalogRequests()).hasSize(22);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2).getScheduledAt())
        .isEqualTo(Instant.parse("2026-12-10T23:00:00Z"));
  }

  @Test
  void handleMessageShouldSkipOlderDeliveryAfterNewerSnapshotIsPublished()
      throws IOException, ServiceException {
    // arrange
    handler.handleMessage(ctx, message);

    // act
    handler.handleMessage(ctx, new CatalogRefreshMessage("pokemon_cn", "2026-12-09T23:00:00Z", 2));

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(22);
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2).getScheduledAt())
        .isEqualTo(Instant.parse(message.scheduledAt()));
  }

  @Test
  void handleMessageShouldRestartFailedCaptureAndPublishOnRetry()
      throws IOException, ServiceException {
    // arrange
    fetchTcg.seedCatalogPage("pokemon_cn", continuation(20), page(20, 2020));

    // act / assert
    assertThatThrownBy(() -> handler.handleMessage(ctx, message))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("totals changed");
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2)).isNull();
    assertThat(factory.s3Client().listObjectsV2(request -> request.bucket(BUCKET)).contents())
        .isEmpty();

    // arrange
    fetchTcg.seedCatalogPage("pokemon_cn", continuation(20), page(20, 2001));

    // act
    handler.handleMessage(ctx, message);

    // assert
    assertThat(fetchTcg.getCatalogRequests()).hasSize(43);
    assertThat(fetchTcg.getCatalogRequests().get(21).continuation()).isNull();
    assertThat(repository.getLatestSnapshot("pokemon_cn", 2).getSnapshotId())
        .isEqualTo("FAKE_ULID_0000000002");
  }

  private String continuation(int offset) {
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
