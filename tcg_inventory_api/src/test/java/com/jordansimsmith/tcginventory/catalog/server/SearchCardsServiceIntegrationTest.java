package com.jordansimsmith.tcginventory.catalog.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsRequest;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.time.FakeClock;
import java.time.Instant;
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
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughput;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.waiters.DynamoDbWaiter;
import software.amazon.awssdk.services.s3.S3Client;

@Testcontainers
@NullMarked
public class SearchCardsServiceIntegrationTest {
  private static final String TABLE_NAME = "tcg_inventory";
  private static final String BUCKET = "catalog-snapshots";
  private static final String SNAPSHOT_ID = "01HF7YAT000000000000000000";

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();
  @Container private static final S3Container s3Container = new S3Container();

  private static DynamoDbClient dynamoDb;
  private static S3Client s3;

  private CatalogSnapshotStore store;
  private CatalogRepository repository;
  private CatalogSnapshotPrintingLookup lookup;
  private FindCardsService findCardsService;
  private SearchCardsService searchCardsService;
  private FindCardAlternativesService findCardAlternativesService;
  private FindCardImagesService findCardImagesService;
  private FakeClock clock;
  private FakeGamesService games;

  @BeforeAll
  static void setUpBeforeClass() {
    var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create("fake", "fake"));
    dynamoDb =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .credentialsProvider(credentials)
            .build();
    s3 =
        S3Client.builder()
            .endpointOverride(s3Container.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .credentialsProvider(credentials)
            .forcePathStyle(true)
            .build();

    dynamoDb.createTable(
        request ->
            request
                .tableName(TABLE_NAME)
                .attributeDefinitions(
                    AttributeDefinition.builder()
                        .attributeName("pk")
                        .attributeType(ScalarAttributeType.S)
                        .build(),
                    AttributeDefinition.builder()
                        .attributeName("sk")
                        .attributeType(ScalarAttributeType.S)
                        .build())
                .keySchema(
                    KeySchemaElement.builder().attributeName("pk").keyType(KeyType.HASH).build(),
                    KeySchemaElement.builder().attributeName("sk").keyType(KeyType.RANGE).build())
                .provisionedThroughput(
                    ProvisionedThroughput.builder()
                        .readCapacityUnits(5L)
                        .writeCapacityUnits(5L)
                        .build()));
    try (var waiter = DynamoDbWaiter.builder().client(dynamoDb).build()) {
      waiter.waitUntilTableExists(request -> request.tableName(TABLE_NAME)).matched();
    }
    s3.createBucket(request -> request.bucket(BUCKET));
  }

  @BeforeEach
  void setUp() {
    DynamoDbUtils.reset(dynamoDb);
    s3.listObjectsV2(request -> request.bucket(BUCKET))
        .contents()
        .forEach(object -> s3.deleteObject(request -> request.bucket(BUCKET).key(object.key())));
    var table =
        DynamoDbEnhancedClient.builder()
            .dynamoDbClient(dynamoDb)
            .build()
            .table(TABLE_NAME, TableSchema.fromBean(CatalogSnapshotItem.class));
    repository = new CatalogRepository(table, dynamoDb);
    store =
        new CatalogSnapshotStore(
            s3, BUCKET, repository, new CatalogSnapshotCodec(new ObjectMapper()));
    clock = new FakeClock();
    clock.setTime(Instant.parse("2026-10-07T21:00:00Z"));
    games = new FakeGamesService();
    lookup = new CatalogSnapshotPrintingLookup(new CatalogSnapshotReader(repository, store, clock));
    findCardsService = new FindCardsService(games, lookup);
    searchCardsService = new SearchCardsService(games, lookup);
    findCardAlternativesService = new FindCardAlternativesService(games, lookup);
    findCardImagesService = new FindCardImagesService(games, lookup);
  }

  @Test
  void catalogEndpointsShouldReadAllGamesFromPublishedV2Snapshots() throws Exception {
    // arrange
    publish(FakeGamesService.MAGIC_THE_GATHERING, List.of(magicProduct(), magicAlternative()));
    publish(
        FakeGamesService.POKEMON_ENGLISH, List.of(product("fetch-en", "Pikachu", "123", "normal")));
    publish(
        FakeGamesService.POKEMON_JAPANESE,
        List.of(product("fetch-jp", "Snorlax", "456", "holofoil")));
    publish(FakeGamesService.POKEMON_CHINESE, List.of(chineseProduct()));
    var context = new RequestContext("alice");

    // act
    var magicBatch =
        findCardsService.findCards(
            context, new FindCardsRequest("mtg", List.of("magic-main", "missing")));
    var englishBatch =
        findCardsService.findCards(context, new FindCardsRequest("pokemon", List.of("123")));
    var japaneseSearch =
        searchCardsService.searchCards(
            context, new SearchCardsRequest("pokemon_jp", "snorlax", "holofoil", null, null));
    var magicSearch =
        searchCardsService.searchCards(
            context, new SearchCardsRequest("mtg", "Lightning", "normal", null, null));
    var alternatives =
        findCardAlternativesService.findCardAlternatives(
            context, new FindCardAlternativesRequest("mtg", "magic-main", "normal", null, null));
    var images =
        findCardImagesService.findCardImages(
            context, new FindCardImagesRequest("pokemon_cn", List.of("cn-card", "cn-card")));

    // assert
    assertThat(magicBatch.cards())
        .extracting(card -> card.externalId())
        .containsExactly("magic-main");
    assertThat(magicBatch.cards().getFirst().setCode()).isNull();
    assertThat(englishBatch.cards()).extracting(card -> card.externalId()).containsExactly("123");
    assertThat(japaneseSearch.cards()).extracting(card -> card.externalId()).containsExactly("456");
    assertThat(magicSearch.cards())
        .extracting(card -> card.externalId())
        .containsExactly("magic-alt", "magic-main");
    assertThat(alternatives.cards())
        .extracting(card -> card.externalId())
        .containsExactly("magic-main", "magic-alt");
    assertThat(images.images()).hasSize(1);
    assertThat(images.images().getFirst().imageUrls().normal())
        .isEqualTo("https://cn.example/card-large.jpg");
  }

  @Test
  void sourceImageUrlsShouldWorkWithoutSnapshotPublication() throws Exception {
    // arrange
    var service = new FindCardImagesService(games, lookup);

    // act
    var magic =
        service.findCardImages(
            new RequestContext("alice"), new FindCardImagesRequest("mtg", List.of("absent")));
    var pokemon =
        service.findCardImages(
            new RequestContext("alice"), new FindCardImagesRequest("pokemon", List.of("absent")));

    // assert
    assertThat(magic.images().getFirst().imageUrls().small()).contains("/cards/absent?");
    assertThat(pokemon.images().getFirst().imageUrls().small()).contains("/product/absent_");
  }

  @Test
  void partialSnapshotObjectShouldNotBeServedBeforeRegistryPublication() throws Exception {
    // arrange
    var partial = snapshot(FakeGamesService.POKEMON_CHINESE, List.of(chineseProduct()));
    store.updateSnapshot(partial, null);

    // act / assert
    assertThatThrownBy(
            () ->
                findCardsService.findCards(
                    new RequestContext("alice"),
                    new FindCardsRequest("pokemon_cn", List.of("cn-card"))))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("catalog is temporarily unavailable");
  }

  private void publish(Game game, List<CatalogSnapshot.Product> products) throws Exception {
    var snapshot = snapshot(game, products);
    store.updateSnapshot(snapshot, null);
    store.publishSnapshot(snapshot, clock.now());
  }

  private CatalogSnapshot snapshot(Game game, List<CatalogSnapshot.Product> products) {
    return new CatalogSnapshot(
        2,
        game.id(),
        "fetchtcg",
        "fetchtcg",
        SNAPSHOT_ID,
        clock.now().getEpochSecond(),
        clock.now().getEpochSecond(),
        new CatalogSnapshot.SourceMetadata(game.id(), "/v3/cards", 100, 1, products.size(), 1),
        null,
        List.of(new CatalogSnapshot.CardSet("set-1", null, "Test Set")),
        products);
  }

  private static CatalogSnapshot.Product magicProduct() {
    return product(
        "fetch-magic-main",
        "Lightning Bolt",
        "normal",
        "scryfallId",
        "magic-main",
        List.of("catalog:name:Lightning Bolt"),
        null);
  }

  private static CatalogSnapshot.Product magicAlternative() {
    return product(
        "fetch-magic-alt",
        "Lightning Bolt (Promo)",
        "normal",
        "scryfallId",
        "magic-alt",
        List.of("catalog:name:Lightning Bolt"),
        null);
  }

  private static CatalogSnapshot.Product chineseProduct() {
    return product(
        "cn-card", "Chinese Pikachu", "normal", null, null, List.of(), "https://cn.example/card");
  }

  private static CatalogSnapshot.Product product(
      String fetchId, String name, String externalId, String finish) {
    return product(
        fetchId, name, finish, "tcgId", externalId, List.of("catalog:name:" + name), null);
  }

  private static CatalogSnapshot.Product product(
      String fetchId,
      String name,
      String finish,
      @Nullable String referenceKey,
      @Nullable String referenceId,
      List<String> alternatives,
      @Nullable String imageBase) {
    var references =
        referenceKey == null
            ? Map.<String, String>of()
            : Map.of(referenceKey, Objects.requireNonNull(referenceId));
    var images =
        imageBase == null
            ? new CatalogSnapshot.Images(null, null)
            : new CatalogSnapshot.Images(
                new CatalogSnapshot.Image(imageBase + "-small.jpg", imageBase + "-large.jpg"),
                null);
    return new CatalogSnapshot.Product(
        fetchId,
        name,
        "en",
        "set-1",
        "1",
        List.of(finish),
        Map.of(finish, new CatalogSnapshot.FetchTcgCard(fetchId, "fetch-set-1")),
        references,
        alternatives,
        images);
  }
}
