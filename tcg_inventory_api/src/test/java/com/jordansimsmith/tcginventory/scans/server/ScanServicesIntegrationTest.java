package com.jordansimsmith.tcginventory.scans.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.queue.FakeQueueClient;
import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.catalog.client.Card;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FakeCatalogService;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import com.jordansimsmith.tcginventory.games.client.FakeGamesService;
import com.jordansimsmith.tcginventory.games.client.Finish;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.games.client.GetGameResponse;
import com.jordansimsmith.tcginventory.games.client.Language;
import com.jordansimsmith.tcginventory.scans.client.ConfirmScanRequest;
import com.jordansimsmith.tcginventory.scans.client.CreateScanRequest;
import com.jordansimsmith.tcginventory.scans.client.DeleteScanRequest;
import com.jordansimsmith.tcginventory.scans.client.DeleteScanRowRequest;
import com.jordansimsmith.tcginventory.scans.client.FindScansRequest;
import com.jordansimsmith.tcginventory.scans.client.GetScanRequest;
import com.jordansimsmith.tcginventory.scans.client.IdentifyScanRequest;
import com.jordansimsmith.tcginventory.scans.client.ScanFile;
import com.jordansimsmith.tcginventory.scans.client.ScanRowStatus;
import com.jordansimsmith.tcginventory.scans.client.ScanSelection;
import com.jordansimsmith.tcginventory.scans.client.ScanStatus;
import com.jordansimsmith.tcginventory.scans.client.ScanSuggestion;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Testcontainers
class ScanServicesIntegrationTest {
  private static final String TABLE_NAME = "scan_services_test";
  private static final String BUCKET = "scan-services-test";
  private static final Instant CREATED_AT = Instant.ofEpochSecond(1_700_000_000);

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();
  @Container private static final S3Container s3Container = new S3Container();

  private static DynamoDbClient dynamoDbClient;
  private static DynamoDbTable<ScanItem> scanTable;
  private static DynamoDbTable<ScanRowItem> scanRowTable;
  private static S3Client s3Client;
  private static S3Presigner s3Presigner;

  private FindScansService findScansService;
  private GetScanService getScanService;
  private FakeCatalogService catalogService;
  private CreateScanService createScanService;
  private DeleteScanRowService deleteScanRowService;
  private DeleteScanService deleteScanService;
  private ScanMutationRepository scanMutationRepository;
  private IdentifyScanService identifyScanService;
  private FakeQueueClient<ScanMessage> scanQueue;
  private ObjectMapper objectMapper;

  @BeforeAll
  static void setUpBeforeClass() {
    var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
    dynamoDbClient =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.US_EAST_1)
            .credentialsProvider(credentials)
            .build();
    var enhancedClient = DynamoDbEnhancedClient.builder().dynamoDbClient(dynamoDbClient).build();
    scanTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(ScanItem.class));
    scanRowTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(ScanRowItem.class));
    DynamoDbUtils.createTable(dynamoDbClient, scanTable);

    s3Client =
        S3Client.builder()
            .endpointOverride(s3Container.getEndpoint())
            .region(Region.US_EAST_1)
            .credentialsProvider(credentials)
            .forcePathStyle(true)
            .build();
    s3Presigner =
        S3Presigner.builder()
            .endpointOverride(s3Container.getEndpoint())
            .region(Region.US_EAST_1)
            .credentialsProvider(credentials)
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build();
    s3Client.createBucket(request -> request.bucket(BUCKET));
  }

  @AfterAll
  static void tearDownAfterClass() {
    s3Presigner.close();
    s3Client.close();
    dynamoDbClient.close();
  }

  @BeforeEach
  void setUp() throws Exception {
    DynamoDbUtils.reset(dynamoDbClient);
    for (var object : s3Client.listObjectsV2(request -> request.bucket(BUCKET)).contents()) {
      s3Client.deleteObject(request -> request.bucket(BUCKET).key(object.key()));
    }
    var readRepository = new ScanReadRepository(scanTable, scanRowTable);
    objectMapper = new ObjectMapper();
    scanQueue = new FakeQueueClient<>();
    scanMutationRepository =
        new ScanMutationRepository(
            scanTable, scanRowTable, dynamoDbClient, () -> CREATED_AT, TABLE_NAME);
    findScansService = new FindScansService(readRepository, objectMapper);
    var scanUploadVerifier = new ScanUploadVerifier(s3Client, BUCKET);
    catalogService = new FakeCatalogService();
    getScanService =
        new GetScanService(readRepository, scanUploadVerifier, catalogService, s3Presigner, BUCKET);
    identifyScanService =
        new IdentifyScanService(
            readRepository, scanMutationRepository, scanUploadVerifier, scanQueue);
    var gamesService = mock(GamesService.class);
    when(gamesService.getGame(any(), any()))
        .thenReturn(
            new GetGameResponse(
                new Game(
                    "mtg",
                    "Magic",
                    "scryfall",
                    Language.ENGLISH,
                    true,
                    true,
                    true,
                    "0.30",
                    "normal",
                    List.of(new Finish("normal", "Normal")),
                    List.of(),
                    List.of(),
                    List.of())));
    createScanService =
        new CreateScanService(
            scanMutationRepository,
            () -> CREATED_AT,
            () -> "01ARZ3NDEKTSV4RRFFQ69G5FAV",
            s3Presigner,
            gamesService,
            BUCKET);
    deleteScanRowService =
        new DeleteScanRowService(readRepository, scanMutationRepository, s3Client, BUCKET);
    deleteScanService =
        new DeleteScanService(readRepository, scanMutationRepository, s3Client, BUCKET);
  }

  @Test
  void createScanShouldPersistSortedRowsAndReturnSignedUploadSlots() throws Exception {
    // arrange
    var request =
        new CreateScanRequest(
            "mtg", "NM", "normal", List.of(new ScanFile("2.jpg", 2L), new ScanFile("10.jpg", 10L)));

    // act
    var response = createScanService.createScan(new RequestContext("alice"), request);

    // assert
    assertThat(response.scanId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
    assertThat(response.rows()).extracting("filename").containsExactly("10.jpg", "2.jpg");
    assertThat(response.rows()).allMatch(row -> row.uploadUrl().startsWith("http"));
    assertThat(response.rows().getFirst().uploadHeaders())
        .containsEntry("Content-Type", "image/jpeg")
        .containsEntry("If-None-Match", "*");
    assertThat(scanRowTable.getItem(scanRowKey("alice", response.scanId(), 1))).isNotNull();
  }

  @Test
  void createScanShouldAcceptChinesePokemonWithBothFinishes() throws Exception {
    // arrange
    var gamesService = mock(GamesService.class);
    when(gamesService.getGame(any(), any()))
        .thenReturn(
            new GetGameResponse(
                new Game(
                    "pokemon_cn",
                    "Pokémon (CN)",
                    "fetchtcg",
                    Language.SIMPLIFIED_CHINESE,
                    true,
                    false,
                    false,
                    null,
                    "normal",
                    List.of(new Finish("normal", "Normal"), new Finish("holofoil", "Holofoil")),
                    List.of(),
                    List.of(),
                    List.of())));
    var service =
        new CreateScanService(
            scanMutationRepository,
            () -> CREATED_AT,
            () -> "01ARZ3NDEKTSV4RRFFQ69G5FAV",
            s3Presigner,
            gamesService,
            BUCKET);
    for (var finish : List.of("normal", "holofoil")) {
      var request =
          new CreateScanRequest("pokemon_cn", "NM", finish, List.of(new ScanFile("1.jpg", 5L)));

      // act
      var response = service.createScan(new RequestContext(finish), request);

      // assert
      var saved = scanTable.getItem(scanKey(finish, response.scanId()));
      assertThat(saved.getGame()).isEqualTo("pokemon_cn");
      assertThat(saved.getFinish()).isEqualTo(finish);
      assertThat(response.rows()).hasSize(1);
    }
  }

  @Test
  void createScanShouldAcceptRiftboundWithBothFinishes() throws Exception {
    // arrange
    var service =
        new CreateScanService(
            scanMutationRepository,
            () -> CREATED_AT,
            () -> "01ARZ3NDEKTSV4RRFFQ69G5FAV",
            s3Presigner,
            new FakeGamesService(),
            BUCKET);
    for (var finish : List.of("normal", "foil")) {
      var request =
          new CreateScanRequest("riftbound", "NM", finish, List.of(new ScanFile("1.jpg", 5L)));

      // act
      var response = service.createScan(new RequestContext(finish), request);

      // assert
      var saved = scanTable.getItem(scanKey(finish, response.scanId()));
      assertThat(saved.getGame()).isEqualTo("riftbound");
      assertThat(saved.getFinish()).isEqualTo(finish);
      assertThat(response.rows()).hasSize(1);
    }
  }

  @Test
  void createScanShouldAccept200FilesAndReject201BeforeWriting() throws Exception {
    // arrange
    var files =
        IntStream.rangeClosed(1, 200)
            .mapToObj(index -> new ScanFile("%03d.jpg".formatted(index), 5L))
            .toList();
    var request = new CreateScanRequest("mtg", "NM", "normal", files);

    // act
    var response = createScanService.createScan(new RequestContext("alice"), request);

    // assert
    assertThat(response.rows()).hasSize(200);
    assertThat(scanTable.getItem(scanKey("alice", response.scanId())).getRowCount()).isEqualTo(200);
    var tooManyFiles =
        IntStream.rangeClosed(1, 201)
            .mapToObj(index -> new ScanFile("%03d.jpg".formatted(index), 5L))
            .toList();
    assertThatThrownBy(
            () ->
                createScanService.createScan(
                    new RequestContext("bob"),
                    new CreateScanRequest("mtg", "NM", "normal", tooManyFiles)))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("a scan must contain between 1 and 200 files");
    assertThat(scanTable.getItem(scanKey("bob", response.scanId()))).isNull();
    assertThat(scanRowTable.getItem(scanRowKey("bob", response.scanId(), 1))).isNull();
  }

  @Test
  void createScanShouldRejectInvalidFilesAndScanMetadata() {
    // arrange
    var invalidRequests =
        List.of(
            new CreateScanRequest("mtg", "INVALID", "normal", List.of(new ScanFile("a.jpg", 1L))),
            new CreateScanRequest("mtg", "NM", "invalid", List.of(new ScanFile("a.jpg", 1L))),
            new CreateScanRequest("mtg", "NM", "normal", List.of(new ScanFile("é.jpg", 1L))),
            new CreateScanRequest("mtg", "NM", "normal", List.of(new ScanFile("a.png", 1L))),
            new CreateScanRequest("mtg", "NM", "normal", List.of(new ScanFile("a.jpg", 0L))),
            new CreateScanRequest(
                "mtg", "NM", "normal", List.of(new ScanFile("a.jpg", 10L * 1024 * 1024 + 1))));
    var duplicateNames =
        new CreateScanRequest(
            "mtg", "NM", "normal", List.of(new ScanFile("a.jpg", 1L), new ScanFile("a.jpg", 2L)));

    // act / assert
    for (var request : invalidRequests) {
      assertThatThrownBy(() -> createScanService.createScan(new RequestContext("alice"), request))
          .isInstanceOf(BadRequestException.class);
    }
    assertThatThrownBy(
            () -> createScanService.createScan(new RequestContext("alice"), duplicateNames))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("scan filenames must be unique");
    assertThat(scanTable.getItem(scanKey("alice", "01ARZ3NDEKTSV4RRFFQ69G5FAV"))).isNull();
  }

  @Test
  void deleteScanRowShouldRequireReviewAndIncrementVersionAtomically() throws Exception {
    // arrange
    putScan("alice", "delete-row", "reviewing", 2);
    scanRowTable.putItem(
        row("alice", "delete-row", 1, "users/alice/scans/delete-row/000001.jpg", 5));
    scanRowTable.putItem(
        row("alice", "delete-row", 2, "users/alice/scans/delete-row/000002.jpg", 5));
    for (int position = 1; position <= 2; position++) {
      s3Client.putObject(
          PutObjectRequest.builder()
              .bucket(BUCKET)
              .key("users/alice/scans/delete-row/%06d.jpg".formatted(position))
              .build(),
          RequestBody.fromBytes(new byte[] {1}));
    }

    // act
    deleteScanRowService.deleteScanRow(
        new RequestContext("alice"), new DeleteScanRowRequest("delete-row", 1));

    // assert
    assertThat(scanTable.getItem(scanKey("alice", "delete-row")).getVersion()).isEqualTo(1L);
    assertThat(scanRowTable.getItem(scanRowKey("alice", "delete-row", 1))).isNull();
    assertThat(scanRowTable.getItem(scanRowKey("alice", "delete-row", 2))).isNotNull();
    assertThat(scanTable.getItem(scanKey("alice", "delete-row")).getRowCount()).isEqualTo(2);
    assertThatThrownBy(
            () ->
                s3Client.headObject(
                    request ->
                        request.bucket(BUCKET).key("users/alice/scans/delete-row/000001.jpg")))
        .isInstanceOfSatisfying(
            S3Exception.class, exception -> assertThat(exception.statusCode()).isEqualTo(404));
  }

  @Test
  void deleteScanRowShouldRejectOtherStatesAndMissingOrForeignRows() {
    // arrange
    for (var status : List.of("uploading", "identifying", "confirming", "confirmed")) {
      putScan("alice", "row-" + status, status, 1);
    }
    putScan("alice", "row-missing", "reviewing", 1);
    scanRowTable.putItem(row("alice", "row-missing", 1, "row-missing-key", 5));

    // act / assert
    for (var status : List.of("uploading", "identifying", "confirming", "confirmed")) {
      assertThatThrownBy(
              () ->
                  deleteScanRowService.deleteScanRow(
                      new RequestContext("alice"), new DeleteScanRowRequest("row-" + status, 1)))
          .isInstanceOf(ConflictException.class);
    }
    assertThatThrownBy(
            () ->
                deleteScanRowService.deleteScanRow(
                    new RequestContext("alice"), new DeleteScanRowRequest("row-missing", 2)))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(
            () ->
                deleteScanRowService.deleteScanRow(
                    new RequestContext("bob"), new DeleteScanRowRequest("row-missing", 1)))
        .isInstanceOf(NotFoundException.class);
    assertThat(scanRowTable.getItem(scanRowKey("alice", "row-missing", 1))).isNotNull();
  }

  @Test
  void deleteScanRowShouldPropagateTransactionCancellationWhenRowDisappears() {
    // arrange
    putScan("alice", "missing-at-write", "reviewing", 1);

    // act / assert
    assertThatThrownBy(() -> scanMutationRepository.deleteScanRow("alice", "missing-at-write", 1))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(scanTable.getItem(scanKey("alice", "missing-at-write")).getVersion()).isNull();
  }

  @Test
  void deleteScanShouldRemoveRowsAndObjectsAfterParent() throws Exception {
    // arrange
    putScan("alice", "delete-scan", "reviewing", 2);
    for (var position : List.of(1, 2)) {
      var key = "users/alice/scans/delete-scan/%06d.jpg".formatted(position);
      scanRowTable.putItem(row("alice", "delete-scan", position, key, 5));
      s3Client.putObject(
          PutObjectRequest.builder().bucket(BUCKET).key(key).build(),
          RequestBody.fromBytes(new byte[] {1}));
    }

    // act
    deleteScanService.deleteScan(new RequestContext("alice"), new DeleteScanRequest("delete-scan"));

    // assert
    assertThat(scanTable.getItem(scanKey("alice", "delete-scan"))).isNull();
    for (var position : List.of(1, 2)) {
      var key = "users/alice/scans/delete-scan/%06d.jpg".formatted(position);
      assertThat(scanRowTable.getItem(scanRowKey("alice", "delete-scan", position))).isNull();
      assertThatThrownBy(() -> s3Client.headObject(request -> request.bucket(BUCKET).key(key)))
          .isInstanceOfSatisfying(
              S3Exception.class, exception -> assertThat(exception.statusCode()).isEqualTo(404));
    }
  }

  @Test
  void deleteScanShouldPropagateConditionalCheckFailureWhenScanIsNoLongerReviewing() {
    // arrange
    putScan("alice", "conditional-delete", "confirming", 1);

    // act / assert
    assertThatThrownBy(() -> scanMutationRepository.deleteScan("alice", "conditional-delete"))
        .isInstanceOf(ConditionalCheckFailedException.class);
    assertThat(scanTable.getItem(scanKey("alice", "conditional-delete"))).isNotNull();
  }

  @Test
  void deleteScanShouldRejectEveryNonReviewingState() {
    // arrange
    var statuses = List.of("uploading", "identifying", "confirming", "confirmed");
    for (var status : statuses) {
      putScan("alice", "not-reviewing-" + status, status, 1);
    }

    // act/assert
    for (var status : statuses) {
      assertThatThrownBy(
              () ->
                  deleteScanService.deleteScan(
                      new RequestContext("alice"),
                      new DeleteScanRequest("not-reviewing-" + status)))
          .isInstanceOf(ConflictException.class);
    }
  }

  @Test
  void deleteScanShouldReturnNotFoundForMissingOrForeignScans() {
    // arrange
    putScan("alice", "private-delete", "reviewing", 0);

    // act / assert
    assertThatThrownBy(
            () ->
                deleteScanService.deleteScan(
                    new RequestContext("bob"), new DeleteScanRequest("private-delete")))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(
            () ->
                deleteScanService.deleteScan(
                    new RequestContext("alice"), new DeleteScanRequest("missing-delete")))
        .isInstanceOf(NotFoundException.class);
    assertThat(scanTable.getItem(scanKey("alice", "private-delete"))).isNotNull();
  }

  @Test
  void deleteScanShouldFailAfterConfirmationHasStarted() {
    // arrange
    putScan("alice", "confirming-delete", "confirming", 1);

    // act / assert
    assertThatThrownBy(
            () ->
                deleteScanService.deleteScan(
                    new RequestContext("alice"), new DeleteScanRequest("confirming-delete")))
        .isInstanceOf(ConflictException.class);
    assertThat(scanTable.getItem(scanKey("alice", "confirming-delete"))).isNotNull();
  }

  @Test
  void findScansShouldReturnNewestFirstPagesAndRoundTripContinuation() throws Exception {
    // arrange
    putScan("alice", "scan-001", "uploading", 1);
    putScan("alice", "scan-002", "reviewing", 2);
    putScan("alice", "scan-003", "confirmed", 3);

    // act
    var firstPage =
        findScansService.findScans(new RequestContext("alice"), new FindScansRequest(2, null));
    var secondPage =
        findScansService.findScans(
            new RequestContext("alice"), new FindScansRequest(2, firstPage.nextContinuation()));

    // assert
    assertThat(firstPage.scans()).extracting("scanId").containsExactly("scan-003", "scan-002");
    assertThat(firstPage.nextContinuation()).isNotBlank();
    assertThat(secondPage.scans()).extracting("scanId").containsExactly("scan-001");
    assertThat(secondPage.nextContinuation()).isNull();
  }

  @Test
  void findScansShouldUseDefaultLimitAndAcceptMaximumLimit() throws Exception {
    // arrange
    for (int index = 1; index <= 21; index++) {
      putScan("alice", "scan-%03d".formatted(index), "reviewing", index);
    }

    // act
    var defaultPage =
        findScansService.findScans(new RequestContext("alice"), new FindScansRequest(null, null));
    var maximumPage =
        findScansService.findScans(new RequestContext("alice"), new FindScansRequest(100, null));

    // assert
    assertThat(defaultPage.scans()).hasSize(20);
    assertThat(defaultPage.scans().getFirst().scanId()).isEqualTo("scan-021");
    assertThat(defaultPage.nextContinuation()).isNotBlank();
    assertThat(maximumPage.scans()).hasSize(21);
    assertThat(maximumPage.nextContinuation()).isNull();
  }

  @Test
  void findScansShouldRejectInvalidLimitsAndMalformedContinuations() {
    // arrange
    var ctx = new RequestContext("alice");

    // act / assert
    for (var limit : List.of(0, -1)) {
      assertThatThrownBy(() -> findScansService.findScans(ctx, new FindScansRequest(limit, null)))
          .isInstanceOf(BadRequestException.class)
          .hasMessage("limit must be positive");
    }
    assertThatThrownBy(() -> findScansService.findScans(ctx, new FindScansRequest(101, null)))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("limit must not exceed 100");
    assertThatThrownBy(
            () -> findScansService.findScans(ctx, new FindScansRequest(null, "invalid-token")))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("Invalid continuation");
  }

  @Test
  void getScanShouldPreserveMetadataRetainedPositionsAndProjectPendingRows() throws Exception {
    // arrange
    var card =
        new Card(
            "mtg",
            "printing-1",
            "Catalog name",
            "set",
            "Set name",
            "1",
            new ImageUrls("small.jpg", "normal.jpg"),
            List.of("normal", "foil"));
    catalogService.seedCard(card, Map.of());
    var scan = scan("alice", "scan-1", "reviewing", 8);
    scan.setImportId("import-1");
    scanTable.putItem(scan);
    var suggested = row("alice", "scan-1", 1, "suggested-key", 10);
    suggested.setStatus("suggested");
    suggested.setSuggestions(
        List.of(ScanRowItem.ScanSuggestion.create("printing-1", "Card name", 0.92)));
    var pending = row("alice", "scan-1", 5, "pending-key", 10);
    pending.setNeedsReview(true);
    pending.setSuggestions(null);
    scanRowTable.putItem(suggested);
    scanRowTable.putItem(pending);

    // act
    var response =
        getScanService.getScan(new RequestContext("alice"), new GetScanRequest("scan-1"));

    // assert
    assertThat(response.scanId()).isEqualTo("scan-1");
    assertThat(response.game()).isEqualTo("mtg");
    assertThat(response.status()).isEqualTo(ScanStatus.REVIEWING);
    assertThat(response.condition()).isEqualTo("NM");
    assertThat(response.finish()).isEqualTo("normal");
    assertThat(response.rowCount()).isEqualTo(8);
    assertThat(response.importId()).isEqualTo("import-1");
    assertThat(response.createdAt()).isEqualTo(CREATED_AT.getEpochSecond());
    assertThat(response.rows()).extracting("scanPosition").containsExactly(1, 5);
    assertThat(response.rows().getFirst().status()).isEqualTo(ScanRowStatus.SUGGESTED);
    assertThat(response.rows().getFirst().suggestions())
        .containsExactly(new ScanSuggestion(0.92, card));
    assertThat(response.rows().get(1).status()).isNull();
    assertThat(response.rows().get(1).needsReview()).isTrue();
    assertThat(response.rows().get(1).suggestions()).isEmpty();
    assertThat(response.rows()).allMatch(row -> row.sourceUrl() != null);
    var json = objectMapper.readTree(objectMapper.writeValueAsString(response));
    var suggestion = json.get("rows").get(0).get("suggestions").get(0);
    assertThat(suggestion.get("score").asDouble()).isEqualTo(0.92);
    assertThat(suggestion.get("card").get("external_id").asText()).isEqualTo("printing-1");
    assertThat(suggestion.get("card").get("available_finishes").get(1).asText()).isEqualTo("foil");
    assertThat(suggestion.has("external_id")).isFalse();
  }

  @Test
  void getScanShouldRetrieveCatalogCardsForEverySuggestion() throws Exception {
    // arrange
    var ctx = new RequestContext("alice");
    var scan = scan("alice", "scan-catalog", "reviewing", 2);
    scan.setGame("pokemon_jp");
    scanTable.putItem(scan);
    var firstCard =
        new Card(
            "pokemon_jp",
            "566488",
            "Snorlax",
            "SV2a",
            "Pokémon 151",
            "143/165",
            new ImageUrls("small-1.jpg", "normal-1.jpg"),
            List.of("normal"));
    var secondCard =
        new Card(
            "pokemon_jp",
            "566685",
            "Snorlax (Poké Ball Pattern)",
            "SV2a",
            "Pokémon 151",
            "143/165",
            new ImageUrls("small-2.jpg", "normal-2.jpg"),
            List.of("holofoil"));
    catalogService.seedCard(firstCard, Map.of());
    catalogService.seedCard(secondCard, Map.of());
    var catalog = spy(catalogService);
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    var service =
        new GetScanService(
            reads, new ScanUploadVerifier(s3Client, BUCKET), catalog, s3Presigner, BUCKET);
    for (var position : List.of(1, 2)) {
      var row = row("alice", "scan-catalog", position, "image-" + position, 10);
      row.setSuggestions(
          List.of(
              ScanRowItem.ScanSuggestion.create(firstCard.externalId(), "Recognized name", 0.98),
              ScanRowItem.ScanSuggestion.create(secondCard.externalId(), "Recognized name", 0.92)));
      scanRowTable.putItem(row);
    }

    // act
    var response = service.getScan(ctx, new GetScanRequest("scan-catalog"));

    // assert
    assertThat(response.rows())
        .hasSize(2)
        .allSatisfy(
            row ->
                assertThat(row.suggestions())
                    .containsExactly(
                        new ScanSuggestion(0.98, firstCard), new ScanSuggestion(0.92, secondCard)));
    verify(catalog, times(2))
        .getCard(ctx, new GetCardRequest("pokemon_jp", firstCard.externalId()));
    verify(catalog, times(2))
        .getCard(ctx, new GetCardRequest("pokemon_jp", secondCard.externalId()));
    verifyNoMoreInteractions(catalog);
  }

  @Test
  void getScanShouldRetainRowsAndAvailableSuggestionsWhenCatalogCardsAreMissing() throws Exception {
    // arrange
    putScan("alice", "missing-cards", "reviewing", 2);
    var card =
        new Card(
            "mtg",
            "available",
            "Available card",
            "set",
            "Set name",
            "1",
            new ImageUrls("small.jpg", "normal.jpg"),
            List.of("normal"));
    var catalog = mock(CatalogService.class);
    var ctx = new RequestContext("alice");
    for (var externalId : List.of("missing-first", "missing-last", "missing")) {
      when(catalog.getCard(ctx, new GetCardRequest("mtg", externalId)))
          .thenThrow(new NotFoundException("card not found"));
    }
    when(catalog.getCard(ctx, new GetCardRequest("mtg", "available")))
        .thenReturn(new GetCardResponse(card, Map.of()));
    var service =
        new GetScanService(
            new ScanReadRepository(scanTable, scanRowTable),
            new ScanUploadVerifier(s3Client, BUCKET),
            catalog,
            s3Presigner,
            BUCKET);
    var mixed = row("alice", "missing-cards", 1, "mixed.jpg", 10);
    mixed.setStatus("suggested");
    mixed.setSuggestions(
        List.of(
            ScanRowItem.ScanSuggestion.create("missing-first", "Missing card", 0.99),
            ScanRowItem.ScanSuggestion.create("available", "Recognized name", 0.92),
            ScanRowItem.ScanSuggestion.create("missing-last", "Missing card", 0.85)));
    scanRowTable.putItem(mixed);
    var missing = row("alice", "missing-cards", 2, "missing.jpg", 10);
    missing.setStatus("suggested");
    missing.setSuggestions(
        List.of(ScanRowItem.ScanSuggestion.create("missing", "Missing card", 0.95)));
    scanRowTable.putItem(missing);

    // act
    var response = service.getScan(ctx, new GetScanRequest("missing-cards"));

    // assert
    assertThat(response.rows()).extracting("scanPosition").containsExactly(1, 2);
    assertThat(response.rows().getFirst().suggestions())
        .containsExactly(new ScanSuggestion(0.92, card));
    assertThat(response.rows().getFirst().status()).isEqualTo(ScanRowStatus.SUGGESTED);
    assertThat(response.rows().get(1).suggestions()).isEmpty();
    assertThat(response.rows().get(1).status()).isEqualTo(ScanRowStatus.NEEDS_REVIEW);
    assertThat(response.rows().get(1).needsReview()).isTrue();
    assertThat(response.rows()).allSatisfy(row -> assertThat(row.sourceUrl()).isNotBlank());
    assertThat(scanRowTable.getItem(mixed).getSuggestions()).hasSize(3);
    assertThat(scanRowTable.getItem(missing).getSuggestions()).hasSize(1);
  }

  @Test
  void getScanShouldPropagateCatalogUnavailability() throws Exception {
    // arrange
    putScan("alice", "unavailable-catalog", "reviewing", 1);
    var row = row("alice", "unavailable-catalog", 1, "card.jpg", 10);
    row.setSuggestions(List.of(ScanRowItem.ScanSuggestion.create("printing", "Card", 0.95)));
    scanRowTable.putItem(row);
    var catalog = mock(CatalogService.class);
    var failure = new ServiceUnavailableException("catalog is temporarily unavailable");
    when(catalog.getCard(any(), any())).thenThrow(failure);
    var service =
        new GetScanService(
            new ScanReadRepository(scanTable, scanRowTable),
            new ScanUploadVerifier(s3Client, BUCKET),
            catalog,
            s3Presigner,
            BUCKET);

    // act / assert
    assertThatThrownBy(
            () ->
                service.getScan(
                    new RequestContext("alice"), new GetScanRequest("unavailable-catalog")))
        .isSameAs(failure);
  }

  @Test
  void getScanShouldCheckUploadSizeAndContentTypeAndSkipHeadChecksLater() throws Exception {
    // arrange
    putScan("alice", "uploading-scan", "uploading", 4);
    putRow("alice", "uploading-scan", 1, "missing.jpg", "missing", 10);
    putRow("alice", "uploading-scan", 2, "wrong-size.jpg", "wrong-size", 10);
    putRow("alice", "uploading-scan", 3, "wrong-type.jpg", "wrong-type", 10);
    putRow("alice", "uploading-scan", 4, "valid.jpg", "valid", 10);
    putObject("wrong-size", 9, "image/jpeg");
    putObject("wrong-type", 10, "image/png");
    putObject("valid", 10, "image/jpeg");

    // act
    var uploading =
        getScanService.getScan(new RequestContext("alice"), new GetScanRequest("uploading-scan"));
    putScan("alice", "reviewing-scan", "reviewing", 1);
    putRow("alice", "reviewing-scan", 1, "absent-after-upload.jpg", "absent", 10);
    var reviewing =
        getScanService.getScan(new RequestContext("alice"), new GetScanRequest("reviewing-scan"));

    // assert
    assertThat(uploading.rows()).extracting("uploaded").containsExactly(false, false, false, true);
    assertThat(uploading.rows())
        .filteredOn(row -> row.sourceUrl() == null)
        .extracting("scanPosition")
        .containsExactly(1, 2, 3);
    assertThat(uploading.rows().get(3).sourceUrl()).isNotBlank().contains("X-Amz-Expires=3600");
    assertThat(reviewing.rows().getFirst().uploaded()).isTrue();
    assertThat(reviewing.rows().getFirst().sourceUrl()).contains("X-Amz-Expires=3600");
  }

  @Test
  void getScanShouldReturnNotFoundForMissingOrForeignScanAndRejectBlankId() {
    // arrange
    putScan("alice", "private-scan", "reviewing", 1);

    // act / assert
    assertThatThrownBy(
            () -> getScanService.getScan(new RequestContext("alice"), new GetScanRequest(" ")))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("scan_id is required");
    assertThatThrownBy(
            () ->
                getScanService.getScan(
                    new RequestContext("bob"), new GetScanRequest("private-scan")))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Not Found");
    assertThatThrownBy(
            () ->
                getScanService.getScan(new RequestContext("alice"), new GetScanRequest("missing")))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Not Found");
  }

  @Test
  void identifyScanShouldVerifyUploadsAndQueueOnePythonCompatibleMessage() throws Exception {
    // arrange
    putScan("alice", "identify", "uploading", 1);
    putRow("alice", "identify", 1, "card.jpg", "users/alice/scans/identify/000001.jpg", 10);
    putObject("users/alice/scans/identify/000001.jpg", 10, "image/jpeg");

    // act
    var first =
        identifyScanService.identifyScan(
            new RequestContext("alice"), new IdentifyScanRequest("identify"));
    var repeated =
        identifyScanService.identifyScan(
            new RequestContext("alice"), new IdentifyScanRequest("identify"));

    // assert
    assertThat(first).isEqualTo(repeated);
    assertThat(scanTable.getItem(scanKey("alice", "identify")).getStatus())
        .isEqualTo("identifying");
    assertThat(scanQueue.getSends()).hasSize(1);
    var send = scanQueue.getSends().getFirst();
    assertThat(objectMapper.writeValueAsString(send.message()))
        .isEqualTo("{\"user\":\"alice\",\"scan_id\":\"identify\"}");
    assertThat(send.messageGroupId()).isEqualTo("identify");
    assertThat(send.messageDeduplicationId()).isEqualTo("identify#0");
  }

  @Test
  void identifyScanShouldRejectMissingOrMismatchedUploadsWithoutTransition() {
    // arrange
    putScan("alice", "missing", "uploading", 1);
    putRow("alice", "missing", 1, "missing.jpg", "missing", 10);
    putScan("alice", "wrong-size", "uploading", 1);
    putRow("alice", "wrong-size", 1, "wrong-size.jpg", "wrong-size", 10);
    putObject("wrong-size", 9, "image/jpeg");
    putScan("alice", "wrong-type", "uploading", 1);
    putRow("alice", "wrong-type", 1, "wrong-type.jpg", "wrong-type", 10);
    putObject("wrong-type", 10, "image/png");

    // act / assert
    for (var scanId : List.of("missing", "wrong-size", "wrong-type")) {
      assertThatThrownBy(
              () ->
                  identifyScanService.identifyScan(
                      new RequestContext("alice"), new IdentifyScanRequest(scanId)))
          .isInstanceOf(ConflictException.class)
          .hasMessage("all scan files must be uploaded before identification");
      assertThat(scanTable.getItem(scanKey("alice", scanId)).getStatus()).isEqualTo("uploading");
    }
    assertThat(scanQueue.getMessages()).isEmpty();
  }

  @Test
  void identifyScanShouldAcknowledgeLaterStatesWithoutQueueOrUploadChecks() throws Exception {
    // arrange
    for (var status : List.of("identifying", "reviewing", "confirming", "confirmed")) {
      putScan("alice", status, status, 1);
      putRow("alice", status, 1, "missing.jpg", "missing-" + status, 10);
    }

    // act / assert
    for (var status : List.of("identifying", "reviewing", "confirming", "confirmed")) {
      assertThat(
              identifyScanService.identifyScan(
                  new RequestContext("alice"), new IdentifyScanRequest(status)))
          .isNotNull();
    }
    assertThat(scanQueue.getMessages()).isEmpty();
  }

  @Test
  void identifyScanShouldReturnNotFoundForForeignOrMissingScanAndRejectBlankId() {
    // arrange
    putScan("alice", "private", "uploading", 0);

    // act / assert
    assertThatThrownBy(
            () ->
                identifyScanService.identifyScan(
                    new RequestContext("alice"), new IdentifyScanRequest(" ")))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("scan_id is required");
    assertThatThrownBy(
            () ->
                identifyScanService.identifyScan(
                    new RequestContext("bob"), new IdentifyScanRequest("private")))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Not Found");
    assertThatThrownBy(
            () ->
                identifyScanService.identifyScan(
                    new RequestContext("alice"), new IdentifyScanRequest("missing")))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Not Found");
    assertThat(scanQueue.getMessages()).isEmpty();
  }

  @Test
  void identifyScanShouldAdmitConcurrentScansIndependentlyAndQueueOncePerScan() throws Exception {
    // arrange
    for (var scanId : List.of("first", "second")) {
      putScan("alice", scanId, "uploading", 1);
      putRow(
          "alice", scanId, 1, "card.jpg", "users/alice/scans/%s/000001.jpg".formatted(scanId), 10);
      putObject("users/alice/scans/%s/000001.jpg".formatted(scanId), 10, "image/jpeg");
    }

    // act
    var firstRequest = CompletableFuture.runAsync(() -> identifyScan("first"));
    var competingFirstRequest = CompletableFuture.runAsync(() -> identifyScan("first"));
    var concurrentFailure =
        CompletableFuture.allOf(firstRequest, competingFirstRequest)
            .handle((ignored, failure) -> failure)
            .join();
    if (concurrentFailure != null) {
      assertThat(concurrentFailure).hasRootCauseInstanceOf(ConditionalCheckFailedException.class);
    }
    identifyScanService.identifyScan(
        new RequestContext("alice"), new IdentifyScanRequest("second"));

    // assert
    assertThat(scanQueue.getSends()).hasSize(2);
    assertThat(scanQueue.getSends())
        .extracting(send -> send.messageGroupId())
        .containsExactlyInAnyOrder("first", "second");
  }

  @Test
  void confirmScanShouldSaveTwoHundredSelectionsAndSendOnce() throws Exception {
    // arrange
    var user = new RequestContext("alice");
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service =
        new ConfirmScanService(
            new ScanReadRepository(scanTable, scanRowTable), scanMutationRepository, queue);
    putScan(user.user(), "scan", "reviewing", 200);
    var selections =
        IntStream.rangeClosed(1, 200)
            .mapToObj(position -> new ScanSelection(position, "id"))
            .toList();
    for (var selection : selections) {
      putRow(user.user(), "scan", selection.scanPosition(), "card.jpg", "key", 10);
    }
    var request = new ConfirmScanRequest("scan", selections.reversed());

    // act
    service.confirmScan(user, request);
    service.confirmScan(user, request);
    scanMutationRepository.completeScanConfirmation(user.user(), "scan", "import");
    service.confirmScan(user, request);

    // assert
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    assertThat(reads.getScan(user.user(), "scan").getVersion()).isEqualTo(1L);
    assertThat(reads.findScanRows(user.user(), "scan"))
        .hasSize(200)
        .allMatch(row -> "id".equals(row.getSelectedExternalId()));
    assertThat(queue.getSends()).hasSize(1);
    var send = queue.getSends().getFirst();
    assertThat(send.messageGroupId()).isEqualTo("scan");
    assertThat(send.messageDeduplicationId()).isEqualTo("scan");
    assertThat(objectMapper.writeValueAsString(send.message()))
        .isEqualTo("{\"user\":\"alice\",\"scan_id\":\"scan\"}");
  }

  @Test
  void confirmScanShouldRejectInvalidSelectionsAndOtherOwners() {
    // arrange
    var user = new RequestContext("alice");
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service =
        new ConfirmScanService(
            new ScanReadRepository(scanTable, scanRowTable), scanMutationRepository, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);

    // act / assert
    for (var selections :
        List.of(
            List.<ScanSelection>of(),
            List.of(new ScanSelection(1, "id"), new ScanSelection(1, "id")),
            List.of(new ScanSelection(1, "id"), new ScanSelection(2, "id")),
            List.of(new ScanSelection(1, "id"), new ScanSelection(3, " ")))) {
      assertThatThrownBy(
              () -> service.confirmScan(user, new ConfirmScanRequest("scan", selections)))
          .isInstanceOf(BadRequestException.class);
    }
    assertThatThrownBy(() -> service.confirmScan(new RequestContext("bob"), confirmation("id")))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(() -> service.confirmScan(user, new ConfirmScanRequest(" ", List.of())))
        .isInstanceOf(BadRequestException.class);
    putScan(user.user(), "uploading", "uploading", 1);
    assertThatThrownBy(
            () -> service.confirmScan(user, new ConfirmScanRequest("uploading", List.of())))
        .isInstanceOf(ConflictException.class);
    assertThat(queue.getSends()).isEmpty();
  }

  @Test
  void confirmScanShouldRewritePartialSelectionsAfterStorageFailure() throws Exception {
    // arrange
    var user = new RequestContext("alice");
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    var writes = spy(scanMutationRepository);
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service = new ConfirmScanService(reads, writes, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    var failure = new IllegalStateException("storage unavailable");
    doThrow(failure).when(writes).updateScanRowSelection("alice", "scan", 1, 3, "old");

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("old"))).isSameAs(failure);
    assertThat(reads.getScan("alice", "scan").getStatus()).isEqualTo("reviewing");
    assertThat(reads.findScanRows("alice", "scan"))
        .extracting(ScanRowItem::getSelectedExternalId)
        .containsExactly("old", null);
    assertThat(queue.getSends()).isEmpty();

    service.confirmScan(user, confirmation("new"));

    assertThat(reads.findScanRows("alice", "scan"))
        .extracting(ScanRowItem::getSelectedExternalId)
        .containsExactly("new", "new");
    assertThat(queue.getSends()).hasSize(1);
    assertThatThrownBy(() -> scanMutationRepository.deleteScanRow("alice", "scan", 1))
        .isInstanceOf(TransactionCanceledException.class);
  }

  @Test
  void confirmScanShouldPreventAnOverlappingRequestFromOverwritingWinningSelections()
      throws Exception {
    // arrange
    var user = new RequestContext("alice");
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    var writes = spy(scanMutationRepository);
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service = new ConfirmScanService(reads, writes, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    doAnswer(
            invocation -> {
              service.confirmScan(user, confirmation("winner"));
              return invocation.callRealMethod();
            })
        .when(writes)
        .updateScanRowSelection("alice", "scan", 1, 3, "loser");

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("loser")))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(reads.findScanRows("alice", "scan"))
        .extracting(ScanRowItem::getSelectedExternalId)
        .containsExactly("winner", "winner");
    assertThat(queue.getSends()).hasSize(1);
  }

  @Test
  void confirmScanShouldRejectAReviewChangedByRowDeletion() {
    // arrange
    var user = new RequestContext("alice");
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    var writes = spy(scanMutationRepository);
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service = new ConfirmScanService(reads, writes, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    doAnswer(
            invocation -> {
              scanMutationRepository.deleteScanRow("alice", "scan", 3);
              return invocation.callRealMethod();
            })
        .when(writes)
        .updateScanRowSelection("alice", "scan", 1, 3, "id");

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("id")))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(reads.getScan("alice", "scan").getStatus()).isEqualTo("reviewing");
    assertThat(reads.findScanRows("alice", "scan"))
        .extracting(ScanRowItem::getScanPosition)
        .containsExactly(1);
    assertThat(queue.getSends()).isEmpty();
  }

  @Test
  void confirmScanShouldPropagateValidationFailureWhenReviewChangesBeforeRowsAreRead() {
    // arrange
    var user = new RequestContext("alice");
    var reads = spy(new ScanReadRepository(scanTable, scanRowTable));
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service = new ConfirmScanService(reads, scanMutationRepository, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    doAnswer(
            invocation -> {
              scanMutationRepository.deleteScanRow("alice", "scan", 3);
              return invocation.callRealMethod();
            })
        .when(reads)
        .findScanRows("alice", "scan");

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("id")))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("every retained scan row must be selected exactly once");
    assertThat(queue.getSends()).isEmpty();
  }

  @Test
  void confirmScanShouldPropagateFailedVersionClaim() {
    // arrange
    var user = new RequestContext("alice");
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    var writes = spy(scanMutationRepository);
    var queue = new FakeQueueClient<ScanConfirmationMessage>();
    var service = new ConfirmScanService(reads, writes, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    doAnswer(
            invocation -> {
              scanMutationRepository.deleteScanRow("alice", "scan", 3);
              return invocation.callRealMethod();
            })
        .when(writes)
        .claimScanConfirmation("alice", "scan", 0);

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("id")))
        .isInstanceOf(ConditionalCheckFailedException.class);
    assertThat(reads.findScanRows("alice", "scan"))
        .allMatch(row -> row.getSelectedExternalId() == null);
    assertThat(queue.getSends()).isEmpty();
  }

  @Test
  void confirmScanShouldLeaveFailedDispatchForManualEnqueue() throws Exception {
    // arrange
    var user = new RequestContext("alice");
    var reads = new ScanReadRepository(scanTable, scanRowTable);
    @SuppressWarnings("unchecked")
    var queue = (QueueClient<ScanConfirmationMessage>) mock(QueueClient.class);
    var service = new ConfirmScanService(reads, scanMutationRepository, queue);
    putScan(user.user(), "scan", "reviewing", 3);
    putRow(user.user(), "scan", 1, "card.jpg", "key", 10);
    putRow(user.user(), "scan", 3, "card.jpg", "key", 10);
    var message = new ScanConfirmationMessage("alice", "scan");
    var failure = new IllegalStateException("queue unavailable");
    doThrow(failure).when(queue).send(message, "scan", "scan");

    // act / assert
    assertThatThrownBy(() -> service.confirmScan(user, confirmation("id"))).isSameAs(failure);
    assertThat(reads.getScan("alice", "scan").getStatus()).isEqualTo("confirming");
    service.confirmScan(user, confirmation("other"));
    verify(queue).send(message, "scan", "scan");
    verifyNoMoreInteractions(queue);
    assertThat(reads.findScanRows("alice", "scan"))
        .extracting(ScanRowItem::getSelectedExternalId)
        .containsExactly("id", "id");
  }

  private static ConfirmScanRequest confirmation(String externalId) {
    return new ConfirmScanRequest(
        "scan", List.of(new ScanSelection(1, externalId), new ScanSelection(3, externalId)));
  }

  private static ScanItem scan(String user, String scanId, String status, int rowCount) {
    var scan = ScanItem.create(user, "mtg", scanId, "NM", "normal", rowCount, CREATED_AT);
    scan.setStatus(status);
    return scan;
  }

  private static Key scanKey(String user, String scanId) {
    return Key.builder()
        .partitionValue(ScanItem.formatPk(user))
        .sortValue(ScanItem.formatSk(scanId))
        .build();
  }

  private static Key scanRowKey(String user, String scanId, int position) {
    return Key.builder()
        .partitionValue(ScanRowItem.formatPk(user, scanId))
        .sortValue(ScanRowItem.formatSk(position))
        .build();
  }

  private static void putScan(String user, String scanId, String status, int rowCount) {
    scanTable.putItem(scan(user, scanId, status, rowCount));
  }

  private static ScanRowItem row(
      String user, String scanId, int position, String key, long sizeBytes) {
    return ScanRowItem.create(
        user, scanId, position, "row-%d.jpg".formatted(position), sizeBytes, key);
  }

  private static void putRow(
      String user, String scanId, int position, String filename, String key, long sizeBytes) {
    var row = ScanRowItem.create(user, scanId, position, filename, sizeBytes, key);
    scanRowTable.putItem(row);
  }

  private static void putObject(String key, int sizeBytes, String contentType) {
    s3Client.putObject(
        PutObjectRequest.builder().bucket(BUCKET).key(key).contentType(contentType).build(),
        RequestBody.fromBytes(new byte[sizeBytes]));
  }

  private void identifyScan(String scanId) {
    try {
      identifyScanService.identifyScan(
          new RequestContext("alice"), new IdentifyScanRequest(scanId));
    } catch (ServiceException e) {
      throw new RuntimeException(e);
    }
  }
}
