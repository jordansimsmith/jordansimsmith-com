package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.TcgInventoryTestFactory;
import com.jordansimsmith.tcginventory.catalog.client.CatalogPrinting;
import com.jordansimsmith.tcginventory.catalog.client.FetchTcgCard;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Testcontainers
public class CatalogSnapshotStoreIntegrationTest {
  private static final String BUCKET = "api.tcg-inventory.jordansimsmith.com";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();
  @Container private static final S3Container s3Container = new S3Container();

  private TcgInventoryTestFactory factory;
  private CatalogSnapshotStore store;
  private CatalogRepository repository;
  private CatalogSnapshotReader reader;
  private DynamoDbTable<CatalogSnapshotItem> snapshotTable;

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
    var s3Client = factory.s3Client();
    s3Client
        .listObjectsV2(request -> request.bucket(BUCKET).prefix("catalogs/tcgcsv/"))
        .contents()
        .forEach(
            object -> s3Client.deleteObject(request -> request.bucket(BUCKET).key(object.key())));
    s3Client
        .listObjectsV2(request -> request.bucket(BUCKET).prefix("catalogs/v2/"))
        .contents()
        .forEach(
            object -> s3Client.deleteObject(request -> request.bucket(BUCKET).key(object.key())));
    snapshotTable =
        factory
            .dynamoDbEnhancedClient()
            .table(
                factory.tableDefinition().tableName(),
                TableSchema.fromBean(CatalogSnapshotItem.class));
    repository = new CatalogRepository(snapshotTable, factory.dynamoDbClient());
    store =
        new CatalogSnapshotStore(
            factory.s3Client(),
            BUCKET,
            repository,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));
    reader = factory.catalogSnapshotReader();
  }

  @Test
  void catalogSnapshotReaderShouldLoadAndIndexSnapshotFromRegistryKey() throws Exception {
    // arrange
    var snapshot = fetchSnapshot("pokemon", "2026-10-07T20:06:09Z");
    var s3Key = "catalogs/v2/custom/published-snapshot.json.gz";
    var bytes = new CatalogSnapshotCodec(factory.objectMapper()).encodeGzip(snapshot);
    factory
        .s3Client()
        .putObject(
            request -> request.bucket(BUCKET).key(s3Key).contentType("application/gzip"),
            RequestBody.fromBytes(bytes));
    repository.createSnapshot(
        CatalogSnapshotItem.create(
            2,
            snapshot.game(),
            snapshot.snapshotId(),
            null,
            Instant.ofEpochSecond(snapshot.createdAt()),
            Instant.parse("2026-10-08T01:00:00Z"),
            s3Key,
            "checksum"));

    // act
    var indexed = reader.getSnapshot("pokemon");

    // assert
    assertThat(indexed.snapshot()).isEqualTo(snapshot);
    assertThat(indexed.setsById()).containsEntry("set-id", snapshot.sets().getFirst());
    assertThat(indexed.productsById())
        .containsEntry("fetch-card-id", snapshot.products().getFirst());
    assertThat(indexed.productsBySource().get("tcgplayer"))
        .containsEntry("25", snapshot.products());
    assertThat(indexed.productsBySource().get("fetchtcg"))
        .containsEntry("fetch-card-id", snapshot.products());
    assertThat(indexed.productsBySource().get("scryfall")).isEmpty();
    assertThatThrownBy(() -> indexed.productsById().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> indexed.productsBySource().get("tcgplayer").clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> indexed.productsBySource().get("tcgplayer").get("25").clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void catalogSnapshotReaderShouldIgnoreV1AndUnpublishedPartialSnapshots() throws Exception {
    // arrange
    store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    store.updateSnapshot(fetchSnapshot("pokemon", "2026-10-08T20:06:09Z"), null);

    // act/assert
    assertThatThrownBy(() -> reader.getSnapshot("pokemon"))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable");
  }

  @Test
  void catalogSnapshotReaderShouldChoosePublishedSnapshotWhileNewerCaptureIsPartial()
      throws Exception {
    // arrange
    var published = fetchSnapshot("pokemon", "2026-10-07T20:06:09Z");
    publishV2Snapshot(published);
    store.updateSnapshot(fetchSnapshot("pokemon", "2026-10-08T20:06:09Z"), null);

    // act
    var indexed = reader.getSnapshot("pokemon");

    // assert
    assertThat(indexed.snapshot().snapshotId()).isEqualTo(published.snapshotId());
  }

  @Test
  void catalogSnapshotReaderShouldCacheByGameAndRefreshAtFiveMinutes() throws Exception {
    // arrange
    var firstPokemon = fetchSnapshot("pokemon", "2026-10-07T20:06:09Z");
    var mtg = fetchSnapshot("mtg", "2026-10-07T20:06:09Z");
    publishV2Snapshot(firstPokemon);
    publishV2Snapshot(mtg);
    var latestPokemon = spy(repository);
    var snapshotStore = spy(store);
    var cache = new CatalogSnapshotReader(latestPokemon, snapshotStore, factory.clock());
    var pokemonSnapshot = cache.getSnapshot("pokemon");
    var mtgSnapshot = cache.getSnapshot("mtg");
    factory.fakeClock().setTime(factory.clock().now().plusSeconds(299));

    // act
    var cachedPokemon = cache.getSnapshot("pokemon");
    publishV2Snapshot(fetchSnapshot("pokemon", "2026-10-08T20:06:09Z"));
    factory.fakeClock().setTime(factory.clock().now().plusSeconds(1));
    var refreshedPokemon = cache.getSnapshot("pokemon");
    var cachedMtg = cache.getSnapshot("mtg");

    // assert
    assertThat(cachedPokemon).isSameAs(pokemonSnapshot);
    assertThat(refreshedPokemon.snapshot().snapshotId()).isEqualTo("2026-10-08T20:06:09Z");
    assertThat(cachedMtg).isSameAs(mtgSnapshot);
    verify(latestPokemon, times(2)).getLatestSnapshot("pokemon", 2);
    verify(latestPokemon, times(2)).getLatestSnapshot("mtg", 2);
    verify(snapshotStore, times(3)).getPublishedSnapshot(any(CatalogSnapshotItem.class));
  }

  @Test
  void catalogSnapshotReaderShouldFailRatherThanServeExpiredCacheOnUnreadableRefresh()
      throws Exception {
    // arrange
    var first = fetchSnapshot("pokemon", "2026-10-07T20:06:09Z");
    publishV2Snapshot(first);
    var cached = reader.getSnapshot("pokemon");
    factory.fakeClock().setTime(factory.clock().now().plusSeconds(300));
    var unreadable = fetchSnapshot("pokemon", "2026-10-08T20:06:09Z");
    var unreadableItem = publishV2Snapshot(unreadable);
    factory
        .s3Client()
        .putObject(
            request -> request.bucket(BUCKET).key(unreadableItem.getS3Key()),
            RequestBody.fromBytes(gzip("{not json".getBytes(StandardCharsets.UTF_8))));

    // act/assert
    assertThatThrownBy(() -> reader.getSnapshot("pokemon"))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable")
        .hasCauseInstanceOf(IOException.class);

    // act
    factory
        .s3Client()
        .putObject(
            request -> request.bucket(BUCKET).key(unreadableItem.getS3Key()),
            RequestBody.fromBytes(
                new CatalogSnapshotCodec(factory.objectMapper()).encodeGzip(unreadable)));
    var refreshed = reader.getSnapshot("pokemon");

    // assert
    assertThat(refreshed.snapshot()).isEqualTo(unreadable);
    assertThat(cached.snapshot().snapshotId()).isEqualTo(first.snapshotId());
  }

  @Test
  void catalogSnapshotReaderShouldReturnUnavailableWhenPublishedArtifactIsMissing() {
    // arrange
    var snapshot = fetchSnapshot("pokemon", "2026-10-07T20:06:09Z");
    repository.createSnapshot(
        CatalogSnapshotItem.create(
            2,
            snapshot.game(),
            snapshot.snapshotId(),
            null,
            Instant.ofEpochSecond(snapshot.createdAt()),
            Instant.parse("2026-10-08T01:00:00Z"),
            "catalogs/v2/pokemon/snapshots/missing/snapshot.json.gz",
            "checksum"));

    // act/assert
    assertThatThrownBy(() -> reader.getSnapshot("pokemon"))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable")
        .hasCauseInstanceOf(SdkException.class);
  }

  @Test
  void findCardsShouldReadSnapshotPublishedByStore() throws Exception {
    // arrange
    store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));

    // act
    var response =
        factory
            .catalogService()
            .findCards(
                new RequestContext("alice"),
                new FindCardsRequest("pokemon", List.of("25", "025", "25", "missing")));

    // assert
    assertThat(response.cards())
        .containsExactly(
            new CatalogPrinting(
                "pokemon", "25", "Pikachu", "BASE", "Base Set", "58", List.of("normal")));
  }

  @Test
  void getCardShouldReadV2SnapshotAndKeepBulkLookupOnV1() throws Exception {
    // arrange
    store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    publishV2Snapshot(fetchSnapshot("pokemon", "2026-10-07T20:06:09Z"));
    var service = factory.catalogService();

    // act
    var card = service.getCard(new RequestContext("alice"), new GetCardRequest("pokemon", "25"));
    var printings =
        service.findCards(
            new RequestContext("alice"), new FindCardsRequest("pokemon", List.of("25")));

    // assert
    assertThat(card.card().name()).isEqualTo("Pikachu");
    assertThat(card.card().collectorNumber()).isEqualTo("25");
    assertThat(card.card().availableFinishes()).containsExactly("normal");
    assertThat(card.card().imageUrls().small())
        .isEqualTo("https://tcgplayer-cdn.tcgplayer.com/product/25_200w.jpg");
    assertThat(card.fetchTcgCards())
        .containsEntry("normal", List.of(new FetchTcgCard("fetch-card-id", "set-id")));
    assertThat(printings.cards())
        .containsExactly(
            new CatalogPrinting(
                "pokemon", "25", "Pikachu", "BASE", "Base Set", "58", List.of("normal")));
    assertThatThrownBy(
            () ->
                service.getCard(new RequestContext("alice"), new GetCardRequest("pokemon", "025")))
        .isInstanceOf(NotFoundException.class);

    // act / assert
    var secondSnapshot =
        fetchSnapshot("pokemon", "2026-10-07T20:07:09Z", "26", "fetch-card-26", "Raichu");
    publishV2Snapshot(secondSnapshot);
    store.createSnapshot(snapshot("pokemon", "2026-10-07T20:07:09Z", "Raichu", 26));

    var clock = factory.fakeClock();
    clock.setTime(clock.now().plusSeconds(300));
    assertThat(
            service
                .getCard(new RequestContext("alice"), new GetCardRequest("pokemon", "26"))
                .card()
                .name())
        .isEqualTo("Raichu");
  }

  @Test
  void findCardsShouldFailWhenNoSnapshotIsPublished() {
    // arrange
    var service = factory.catalogService();

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCards(
                    new RequestContext("alice"), new FindCardsRequest("pokemon", List.of("25"))))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable");
    assertThatThrownBy(
            () -> service.getCard(new RequestContext("alice"), new GetCardRequest("pokemon", "25")))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable");
  }

  @Test
  void getCardShouldReturnUnavailableWhenSnapshotArtifactIsUnreadable() throws Exception {
    // arrange
    var item = publishV2Snapshot(fetchSnapshot("pokemon", "2026-10-07T20:06:09Z"));
    factory
        .s3Client()
        .putObject(
            request -> request.bucket(BUCKET).key(item.getS3Key()),
            RequestBody.fromBytes(gzip("{not json".getBytes(StandardCharsets.UTF_8))));

    // act / assert
    assertThatThrownBy(
            () ->
                factory
                    .catalogService()
                    .getCard(new RequestContext("alice"), new GetCardRequest("pokemon", "25")))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable")
        .hasCauseInstanceOf(IOException.class);
  }

  @Test
  void createSnapshotShouldPublishAndLoadArtifact() throws Exception {
    // arrange
    var snapshot = snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25);

    // act
    var item = store.createSnapshot(snapshot);

    // assert
    assertThat(item.getPk()).isEqualTo("CATALOG#pokemon");
    assertThat(item.getSk()).isEqualTo("SNAPSHOT#2026-10-07T20:06:09Z");
    assertThat(item.getS3Key())
        .isEqualTo("catalogs/tcgcsv/pokemon/snapshots/2026-10-07T20:06:09Z.json.gz");
    assertThat(item.getChecksumSha256()).hasSize(64);
    var storedItem =
        factory
            .dynamoDbClient()
            .getItem(
                request ->
                    request
                        .tableName(factory.tableDefinition().tableName())
                        .consistentRead(true)
                        .key(
                            Map.of(
                                CatalogSnapshotItem.PK,
                                AttributeValue.builder().s(item.getPk()).build(),
                                CatalogSnapshotItem.SK,
                                AttributeValue.builder().s(item.getSk()).build())))
            .item();
    assertThat(storedItem)
        .containsOnlyKeys(
            "pk",
            "sk",
            "game",
            "schema_version",
            "snapshot_id",
            "source_updated_at",
            "created_at",
            "s3_key",
            "checksum_sha256");
    assertThat(repository.getSnapshot("pokemon", snapshot.snapshotId(), 1)).isNotNull();
    assertThat(store.getSnapshot(item)).isEqualTo(snapshot);
  }

  @Test
  void publishSnapshotShouldKeepV1AndV2RegistryEntriesIndependent() throws Exception {
    // arrange
    var snapshotId = "2026-10-07T20:06:09Z";

    // act
    var v1Item = store.createSnapshot(snapshot("pokemon", snapshotId, "Pikachu", 25));
    var v2Snapshot = fetchSnapshot("pokemon", snapshotId);
    store.updateSnapshot(v2Snapshot, null);
    var v2Item = store.publishSnapshot(v2Snapshot, Instant.parse("2026-10-08T01:00:00Z"));

    // assert
    assertThat(v1Item.getPk()).isEqualTo("CATALOG#pokemon");
    assertThat(v1Item.getSchemaVersion()).isEqualTo(1);
    assertThat(v2Item.getPk()).isEqualTo("CATALOG#v2#pokemon");
    assertThat(v2Item.getSchemaVersion()).isEqualTo(2);
    assertThat(repository.getSnapshot("pokemon", snapshotId, 1).getPk()).isEqualTo(v1Item.getPk());
    assertThat(repository.getSnapshot("pokemon", snapshotId, 2).getPk()).isEqualTo(v2Item.getPk());
    assertThat(repository.getLatestSnapshot("pokemon", 1).getPk()).isEqualTo(v1Item.getPk());
    assertThat(repository.getLatestSnapshot("pokemon", 2).getPk()).isEqualTo(v2Item.getPk());
    assertThat(v2Item.getS3Key())
        .isEqualTo("catalogs/v2/pokemon/snapshots/" + snapshotId + "/snapshot.json.gz");
  }

  @Test
  void getLatestSnapshotShouldReturnNullWhenNothingHasBeenPublished() {
    // act
    var latestSnapshot = repository.getLatestSnapshot("pokemon", 1);

    // assert
    assertThat(latestSnapshot).isNull();
  }

  @Test
  void getSnapshotShouldPropagateMissingArtifact() throws Exception {
    // arrange
    var item = store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    factory.s3Client().deleteObject(request -> request.bucket(BUCKET).key(item.getS3Key()));

    // act/assert
    assertThatThrownBy(() -> store.getSnapshot(item)).isInstanceOf(NoSuchKeyException.class);
  }

  @Test
  void createSnapshotShouldReuseFirstArtifactAndMetadataWhenObjectAlreadyExists() throws Exception {
    // arrange
    var original = snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25);
    var candidate = snapshot("pokemon", "2026-10-07T20:06:09Z", "Changed candidate", 26);
    var codec = new TcgCsvCatalogArtifactCodec(factory.objectMapper());
    var originalBytes = codec.encodeGzip(original);
    factory
        .s3Client()
        .putObject(
            request ->
                request
                    .bucket(BUCKET)
                    .key(CatalogSnapshotStore.key("pokemon", original.snapshotId()))
                    .contentType("application/gzip"),
            RequestBody.fromBytes(originalBytes));

    // act
    var item = store.createSnapshot(candidate);

    // assert
    assertThat(item.getCreatedAt()).isEqualTo(Instant.ofEpochSecond(original.createdAt()));
    assertThat(item.getChecksumSha256()).isEqualTo(checksum(originalBytes));
    assertThat(store.getSnapshot(item)).isEqualTo(original);
  }

  @Test
  void createSnapshotShouldLeavePreviousLatestWhenUploadFails() throws Exception {
    // arrange
    var published =
        store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    var failingStore =
        new CatalogSnapshotStore(
            factory.s3Client(),
            "missing-catalog-bucket",
            repository,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));

    // act/assert
    assertThatThrownBy(
            () ->
                failingStore.createSnapshot(
                    snapshot("pokemon", "2026-10-08T20:06:09Z", "Raichu", 26)))
        .isInstanceOf(RuntimeException.class);
    assertThat(repository.getLatestSnapshot("pokemon", 1).getSnapshotId())
        .isEqualTo(published.getSnapshotId());
  }

  @Test
  void createSnapshotShouldPropagateUploadConflictAndRecoverOnRetry() throws Exception {
    // arrange
    var published =
        store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    var conflictingS3Client =
        new S3Client() {
          @Override
          public PutObjectResponse putObject(PutObjectRequest request, RequestBody requestBody) {
            throw S3Exception.builder()
                .statusCode(409)
                .message("conditional upload conflict")
                .build();
          }

          @Override
          public String serviceName() {
            return "s3";
          }

          @Override
          public void close() {}
        };
    var conflictingStore =
        new CatalogSnapshotStore(
            conflictingS3Client,
            BUCKET,
            repository,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));
    var candidate = snapshot("pokemon", "2026-10-08T20:06:09Z", "Raichu", 26);

    // act/assert
    assertThatThrownBy(() -> conflictingStore.createSnapshot(candidate))
        .isInstanceOfSatisfying(S3Exception.class, e -> assertThat(e.statusCode()).isEqualTo(409));
    assertThat(repository.getLatestSnapshot("pokemon", 1).getSnapshotId())
        .isEqualTo(published.getSnapshotId());
    assertThat(repository.getSnapshot("pokemon", candidate.snapshotId(), 1)).isNull();

    // act
    var retriedItem = store.createSnapshot(candidate);

    // assert
    assertThat(store.getSnapshot(retriedItem)).isEqualTo(candidate);
  }

  @Test
  void createSnapshotShouldLeavePreviousLatestWhenRegistryWriteFailsAndRetry() throws Exception {
    // arrange
    var published =
        store.createSnapshot(snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25));
    var failingRepository =
        new CatalogRepository(snapshotTable, factory.dynamoDbClient()) {
          @Override
          public CatalogSnapshotItem createSnapshot(CatalogSnapshotItem item) {
            throw new IllegalStateException("registry unavailable");
          }
        };
    var failingStore =
        new CatalogSnapshotStore(
            factory.s3Client(),
            BUCKET,
            failingRepository,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));
    var retry = snapshot("pokemon", "2026-10-08T20:06:09Z", "Raichu", 26);

    // act/assert
    assertThatThrownBy(() -> failingStore.createSnapshot(retry))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("registry unavailable");
    assertThat(repository.getLatestSnapshot("pokemon", 1).getSnapshotId())
        .isEqualTo(published.getSnapshotId());

    // act
    var retriedItem = store.createSnapshot(retry);

    // assert
    assertThat(store.getSnapshot(retriedItem)).isEqualTo(retry);
  }

  @Test
  void createSnapshotShouldRecoverWhenRegistryWriteAcknowledgementIsLost() throws Exception {
    // arrange
    var lostAcknowledgementRepository =
        new CatalogRepository(snapshotTable, factory.dynamoDbClient()) {
          private boolean loseAcknowledgement = true;

          @Override
          public CatalogSnapshotItem createSnapshot(CatalogSnapshotItem item) {
            var created = super.createSnapshot(item);
            if (loseAcknowledgement) {
              loseAcknowledgement = false;
              throw new IllegalStateException("write acknowledgement was lost");
            }
            return created;
          }
        };
    var retryingStore =
        new CatalogSnapshotStore(
            factory.s3Client(),
            BUCKET,
            lostAcknowledgementRepository,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));
    var snapshot = snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25);

    // act/assert
    assertThatThrownBy(() -> retryingStore.createSnapshot(snapshot))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("write acknowledgement was lost");

    // act
    var item = retryingStore.createSnapshot(snapshot);

    // assert
    assertThat(item.getSnapshotId()).isEqualTo(snapshot.snapshotId());
    assertThat(repository.getLatestSnapshot("pokemon", 1).getSnapshotId())
        .isEqualTo(snapshot.snapshotId());
  }

  @Test
  void createSnapshotShouldPropagateRegistryConflictAndRecoverOnRetry() throws Exception {
    // arrange
    var snapshot = snapshot("pokemon", "2026-10-07T20:06:09Z", "Pikachu", 25);
    var published = store.createSnapshot(snapshot);
    var repositoryWithStaleRead =
        new CatalogRepository(snapshotTable, factory.dynamoDbClient()) {
          private boolean returnStaleRead = true;

          @Override
          public CatalogSnapshotItem getSnapshot(
              String game, String snapshotId, int schemaVersion) {
            if (returnStaleRead) {
              returnStaleRead = false;
              return null;
            }
            return super.getSnapshot(game, snapshotId, schemaVersion);
          }
        };
    var retryingStore =
        new CatalogSnapshotStore(
            factory.s3Client(),
            BUCKET,
            repositoryWithStaleRead,
            new TcgCsvCatalogArtifactCodec(factory.objectMapper()),
            new CatalogSnapshotCodec(factory.objectMapper()));

    // act/assert
    assertThatThrownBy(() -> retryingStore.createSnapshot(snapshot))
        .isInstanceOf(ConditionalCheckFailedException.class);

    // act
    var item = retryingStore.createSnapshot(snapshot);

    // assert
    assertThat(item.getSnapshotId()).isEqualTo(published.getSnapshotId());
    assertThat(item.getCreatedAt()).isEqualTo(published.getCreatedAt());
    assertThat(item.getChecksumSha256()).isEqualTo(published.getChecksumSha256());
  }

  @Test
  void latestSnapshotShouldBeOrderedBySourceTimeAndScopedByGame() throws Exception {
    // arrange
    factory
        .dynamoDbClient()
        .putItem(
            PutItemRequest.builder()
                .tableName(factory.tableDefinition().tableName())
                .item(
                    Map.of(
                        CatalogSnapshotItem.PK,
                        AttributeValue.builder().s("CATALOG#pokemon").build(),
                        CatalogSnapshotItem.SK,
                        AttributeValue.builder().s("REFRESH#in-progress").build()))
                .build());
    var newestPokemon = snapshot("pokemon", "2026-10-08T20:06:09Z", "Pikachu", 25);
    var oldestPokemon = snapshot("pokemon", "2026-10-07T20:06:09Z", "Raichu", 26);
    var sameTimeMtg = snapshot("mtg", "2026-10-08T20:06:09Z", "Lightning Bolt", 27);
    store.createSnapshot(newestPokemon);
    store.createSnapshot(sameTimeMtg);

    // act
    var delayed = store.createSnapshot(oldestPokemon);

    // assert
    assertThat(repository.getLatestSnapshot("pokemon", 1).getSnapshotId())
        .isEqualTo(newestPokemon.snapshotId());
    assertThat(repository.getLatestSnapshot("mtg", 1).getSnapshotId())
        .isEqualTo(sameTimeMtg.snapshotId());
    assertThat(delayed.getSnapshotId()).isEqualTo(oldestPokemon.snapshotId());
  }

  private static TcgCsvCatalogSnapshot snapshot(
      String game, String snapshotId, String productName, int productId) {
    var sourceUpdatedAt = Instant.parse(snapshotId);
    return new TcgCsvCatalogSnapshot(
        1,
        game,
        "tcgplayer",
        "tcgcsv",
        game.equals("pokemon") ? 3 : 1,
        snapshotId,
        DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssxx")
            .withZone(ZoneOffset.UTC)
            .format(sourceUpdatedAt),
        sourceUpdatedAt.getEpochSecond(),
        Instant.parse("2026-10-08T01:00:00Z").getEpochSecond(),
        List.of(new TcgCsvCatalogSnapshot.Group(1, "BASE", "Base Set")),
        List.of(
            new TcgCsvCatalogSnapshot.Product(productId, productName, 1, "58", List.of("normal"))));
  }

  private static CatalogSnapshot fetchSnapshot(String game, String snapshotId) {
    return fetchSnapshot(game, snapshotId, "25", "fetch-card-id", "Pikachu");
  }

  private static CatalogSnapshot fetchSnapshot(
      String game, String snapshotId, String externalId, String fetchCardId, String name) {
    return new CatalogSnapshot(
        2,
        game,
        "fetchtcg",
        "fetchtcg",
        snapshotId,
        1,
        2,
        new CatalogSnapshot.SourceMetadata("mtg", "/v1/advanced-search", 100, 1, 1, 1),
        null,
        List.of(new CatalogSnapshot.CardSet("set-id", "SET", "Set")),
        List.of(
            new CatalogSnapshot.Product(
                fetchCardId,
                name,
                "en",
                "set-id",
                externalId,
                List.of("normal"),
                Map.of("normal", new CatalogSnapshot.FetchTcgCard(fetchCardId, "set-id")),
                Map.of("tcgId", externalId),
                List.of(FetchTcgCatalogNormalizer.getAlternativeGroupId(name)),
                new CatalogSnapshot.Images(null, null))));
  }

  private CatalogSnapshotItem publishV2Snapshot(CatalogSnapshot snapshot) throws IOException {
    store.updateSnapshot(snapshot, null);
    return store.publishSnapshot(snapshot, Instant.parse(snapshot.snapshotId()));
  }

  private static String checksum(byte[] bytes) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
  }

  private static byte[] gzip(byte[] bytes) throws Exception {
    var output = new ByteArrayOutputStream();
    try (var gzip = new GZIPOutputStream(output)) {
      gzip.write(bytes);
    }
    return output.toByteArray();
  }
}
