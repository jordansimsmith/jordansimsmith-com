package com.jordansimsmith.tcginventory.sifts.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.client.FakeCatalogService;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FindGamesRequest;
import com.jordansimsmith.tcginventory.games.client.FindGamesResponse;
import com.jordansimsmith.tcginventory.games.client.Finish;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameRequest;
import com.jordansimsmith.tcginventory.games.client.GetGameResponse;
import com.jordansimsmith.tcginventory.games.client.Language;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsRequest;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftRequest;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Testcontainers
class SiftServiceIntegrationTest {
  private static final String TABLE_NAME = "sifts_service_test";
  private static final Instant NOW = Instant.ofEpochSecond(1_700_000_000);
  private static final Game MTG =
      new Game(
          "mtg",
          "Magic: The Gathering",
          "scryfall",
          Language.ENGLISH,
          true,
          true,
          true,
          "0.30",
          "normal",
          List.of(new Finish("normal", "Normal"), new Finish("foil", "Foil")),
          List.of(),
          List.of(),
          List.of());
  private static final String CSV_HEADER =
      "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Purchase price,Purchase"
          + " price currency";
  private static final String CSV =
      CSV_HEADER
          + "\nOpt,DOM,Dominaria,60,Normal,1,opt-id,0.25,USD"
          + "\nSol Ring,CMR,Commander Legends,472,Foil,1,sol-ring-id,10.00,USD";

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  private static DynamoDbClient dynamoDbClient;
  private static DynamoDbTable<SiftItem> siftTable;
  private static DynamoDbTable<SiftRowItem> siftRowTable;
  private static DynamoDbTable<CreateSiftOperationItem> operationTable;

  private SiftReadRepository reads;
  private SiftMutationRepository writes;
  private CreateSiftService createService;
  private FindSiftsService findService;
  private GetSiftService getService;
  private FakeCatalogService catalogService;

  @BeforeAll
  static void createTable() {
    dynamoDbClient =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    var enhancedClient = DynamoDbEnhancedClient.builder().dynamoDbClient(dynamoDbClient).build();
    siftTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(SiftItem.class));
    siftRowTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(SiftRowItem.class));
    operationTable =
        enhancedClient.table(TABLE_NAME, TableSchema.fromBean(CreateSiftOperationItem.class));
    DynamoDbUtils.createTable(dynamoDbClient, siftTable);
  }

  @BeforeEach
  void setUp() {
    DynamoDbUtils.reset(dynamoDbClient);
    reads = new SiftReadRepository(siftTable, siftRowTable, operationTable);
    writes = new SiftMutationRepository(dynamoDbClient, TABLE_NAME);
    var gamesService =
        new GamesService() {
          @Override
          public GetGameResponse getGame(RequestContext ctx, GetGameRequest request) {
            return new GetGameResponse(request.gameId().equals("mtg") ? MTG : pokemonGame());
          }

          @Override
          public FindGamesResponse findGames(RequestContext ctx, FindGamesRequest request) {
            return new FindGamesResponse(List.of(MTG, pokemonGame()));
          }
        };
    catalogService = new FakeCatalogService();
    Clock clock = () -> NOW;
    var counter = new AtomicInteger();
    UlidGenerator ulidGenerator = () -> "sift-" + counter.incrementAndGet();
    createService =
        new CreateSiftService(
            reads, writes, gamesService, new ManaBoxCsvParser(), clock, ulidGenerator);
    findService = new FindSiftsService(reads, new ObjectMapper());
    getService = new GetSiftService(reads, catalogService);
  }

  @Test
  void createsSiftAndReturnsOrderedRowsWithImagesAndIdempotentReceipt() throws Exception {
    // arrange
    var ctx = new RequestContext("alice");
    var request =
        new CreateSiftRequest("operation-1", "mtg", CSV, "scan.csv", new BigDecimal("0.25"));

    // act
    var created = createService.createSift(ctx, request);
    var details = getService.getSift(ctx, new GetSiftRequest(created.siftId()));
    var summaries = findService.findSifts(ctx, new FindSiftsRequest(null, null));
    var replay =
        createService.createSift(
            ctx,
            new CreateSiftRequest(
                "operation-1", "unsupported", "invalid replacement", null, new BigDecimal("-1")));

    // assert
    assertThat(created.siftId()).isEqualTo("sift-1");
    assertThat(replay.siftId()).isEqualTo(created.siftId());
    assertThat(details.filename()).isEqualTo("scan.csv");
    assertThat(details.rowCount()).isEqualTo(2);
    assertThat(details.priceThreshold()).isEqualTo("0.25");
    assertThat(details.priceCurrency()).isEqualTo("USD");
    assertThat(details.createdAt()).isEqualTo(NOW.getEpochSecond());
    assertThat(details.rows()).extracting(row -> row.name()).containsExactly("Sol Ring", "Opt");
    assertThat(details.rows()).extracting(row -> row.position()).containsExactly(1, 2);
    assertThat(details.rows())
        .extracting(row -> row.purchasePrice())
        .containsExactly("10.00", "0.25");
    assertThat(details.rows().getFirst().imageUrls())
        .isEqualTo(new ImageUrls("small/sol-ring-id", "normal/sol-ring-id"));
    assertThat(catalogService.requestedImageIds()).containsExactly("sol-ring-id", "opt-id");
    assertThat(summaries.sifts()).hasSize(1);
    assertThat(summaries.sifts().getFirst().siftId()).isEqualTo(created.siftId());
    assertThat(reads.findRows("alice", created.siftId()))
        .extracting(SiftRowItem::getName)
        .containsExactly("Sol Ring", "Opt");
  }

  @Test
  void rejectsDisabledGamesNegativeThresholdAndSiftsOwnedByAnotherUser() throws Exception {
    // arrange
    var ctx = new RequestContext("alice");
    var created =
        createService.createSift(
            ctx, new CreateSiftRequest("operation-1", "mtg", CSV, null, new BigDecimal("0.25")));

    // act / assert
    assertThatThrownBy(
            () ->
                createService.createSift(
                    ctx,
                    new CreateSiftRequest(
                        "operation-2", "pokemon", CSV, null, new BigDecimal("0.25"))))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("Sifting is unavailable for game: pokemon");
    assertThatThrownBy(
            () ->
                createService.createSift(
                    ctx,
                    new CreateSiftRequest(
                        "operation-3", "mtg", CSV, null, new BigDecimal("-0.01"))))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("price_threshold must be non-negative");
    assertThatThrownBy(
            () ->
                getService.getSift(new RequestContext("bob"), new GetSiftRequest(created.siftId())))
        .isInstanceOf(NotFoundException.class);
  }

  private static Game pokemonGame() {
    return new Game(
        "pokemon",
        "Pokémon (EN)",
        "tcgplayer",
        Language.ENGLISH,
        true,
        false,
        false,
        null,
        "normal",
        List.of(new Finish("normal", "Normal")),
        List.of(),
        List.of(),
        List.of());
  }
}
