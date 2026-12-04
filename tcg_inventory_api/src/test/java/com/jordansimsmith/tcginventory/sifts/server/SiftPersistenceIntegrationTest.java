package com.jordansimsmith.tcginventory.sifts.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.Continuations;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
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
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;

@Testcontainers
public class SiftPersistenceIntegrationTest {
  private static final String TABLE_NAME = "sifts_test";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  private static DynamoDbClient dynamoDbClient;
  private static DynamoDbTable<SiftItem> siftTable;
  private static DynamoDbTable<SiftRowItem> siftRowTable;
  private static DynamoDbTable<CreateSiftOperationItem> createSiftOperationTable;

  private SiftReadRepository readRepository;
  private SiftMutationRepository mutationRepository;

  @BeforeAll
  public static void setUpBeforeClass() {
    dynamoDbClient =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    var enhancedClient = DynamoDbEnhancedClient.builder().dynamoDbClient(dynamoDbClient).build();
    siftTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(SiftItem.class));
    siftRowTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(SiftRowItem.class));
    createSiftOperationTable =
        enhancedClient.table(TABLE_NAME, TableSchema.fromBean(CreateSiftOperationItem.class));
    DynamoDbUtils.createTable(dynamoDbClient, siftTable);
  }

  @BeforeEach
  public void setUp() {
    DynamoDbUtils.reset(dynamoDbClient);
    readRepository = new SiftReadRepository(siftTable, siftRowTable, createSiftOperationTable);
    mutationRepository = new SiftMutationRepository(dynamoDbClient, TABLE_NAME);
  }

  @Test
  public void createSiftShouldPersistMetadataAndOperationWhenRecordsAreNew() {
    // arrange
    var createdAt = Instant.ofEpochSecond(1_700_000_000L);
    var sift = SiftItem.create("alice", "mtg", "sift-1", null, 3, "0.2500", "USD", createdAt);
    var operation = CreateSiftOperationItem.create("alice", "operation-1", "sift-1");

    // act
    mutationRepository.createSift(sift, operation);
    var storedSift = readRepository.getSift("alice", "sift-1");
    var storedOperation = readRepository.getCreateSiftOperation("alice", "operation-1");
    var rawSift =
        dynamoDbClient
            .getItem(
                request ->
                    request
                        .tableName(TABLE_NAME)
                        .consistentRead(true)
                        .key(
                            Map.of(
                                "pk",
                                AttributeValue.fromS("USER#alice"),
                                "sk",
                                AttributeValue.fromS("SIFT#sift-1"))))
            .item();
    var rawOperation =
        dynamoDbClient
            .getItem(
                request ->
                    request
                        .tableName(TABLE_NAME)
                        .consistentRead(true)
                        .key(
                            Map.of(
                                "pk",
                                AttributeValue.fromS("USER#alice#SIFT_OPERATIONS"),
                                "sk",
                                AttributeValue.fromS("CREATE#operation-1"))))
            .item();

    // assert
    assertThat(storedSift.getUser()).isEqualTo("alice");
    assertThat(storedSift.getSiftId()).isEqualTo("sift-1");
    assertThat(storedSift.getGame()).isEqualTo("mtg");
    assertThat(storedSift.getFilename()).isNull();
    assertThat(storedSift.getRowCount()).isEqualTo(3);
    assertThat(storedSift.getPriceThreshold()).isEqualTo("0.2500");
    assertThat(storedSift.getPriceCurrency()).isEqualTo("USD");
    assertThat(storedSift.getCreatedAt()).isEqualTo(createdAt);
    assertThat(rawSift)
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "pk",
                AttributeValue.fromS("USER#alice"),
                "sk",
                AttributeValue.fromS("SIFT#sift-1"),
                "user",
                AttributeValue.fromS("alice"),
                "sift_id",
                AttributeValue.fromS("sift-1"),
                "game",
                AttributeValue.fromS("mtg"),
                "row_count",
                AttributeValue.fromN("3"),
                "price_threshold",
                AttributeValue.fromS("0.2500"),
                "price_currency",
                AttributeValue.fromS("USD"),
                "created_at",
                AttributeValue.fromN("1700000000")));
    assertThat(storedOperation.getUser()).isEqualTo("alice");
    assertThat(storedOperation.getOperationId()).isEqualTo("operation-1");
    assertThat(storedOperation.getSiftId()).isEqualTo("sift-1");
    assertThat(rawOperation)
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "pk",
                AttributeValue.fromS("USER#alice#SIFT_OPERATIONS"),
                "sk",
                AttributeValue.fromS("CREATE#operation-1"),
                "user",
                AttributeValue.fromS("alice"),
                "operation_id",
                AttributeValue.fromS("operation-1"),
                "sift_id",
                AttributeValue.fromS("sift-1")));
  }

  @Test
  public void findRowsShouldPreserveCardOccurrencesAndPricesWhenReadingInPhysicalOrder() {
    // arrange
    var rows =
        List.of(
            SiftRowItem.create(
                "alice",
                "ordered",
                100,
                "Sol Ring",
                "cmr",
                "Commander Legends",
                "472",
                "foil",
                "another/id",
                "10.00"),
            SiftRowItem.create(
                "alice",
                "ordered",
                2,
                "Opt",
                "dom",
                "Dominaria",
                "60",
                "normal",
                "opaque/id",
                null),
            SiftRowItem.create(
                "alice",
                "ordered",
                10,
                "Island",
                "dom",
                "Dominaria",
                "254",
                "normal",
                "island/id",
                "0.25"),
            SiftRowItem.create(
                "alice",
                "ordered",
                1,
                "Opt",
                "dom",
                "Dominaria",
                "60",
                "normal",
                "opaque/id",
                "0.0100"));

    // act
    mutationRepository.createRows(rows);
    var storedRows = readRepository.findRows("alice", "ordered");
    var rawRow =
        dynamoDbClient
            .getItem(
                request ->
                    request
                        .tableName(TABLE_NAME)
                        .consistentRead(true)
                        .key(
                            Map.of(
                                "pk",
                                AttributeValue.fromS("USER#alice#SIFT#ordered"),
                                "sk",
                                AttributeValue.fromS("ROW#0000000001"))))
            .item();
    var rawUnpricedRow =
        dynamoDbClient
            .getItem(
                request ->
                    request
                        .tableName(TABLE_NAME)
                        .consistentRead(true)
                        .key(
                            Map.of(
                                "pk",
                                AttributeValue.fromS("USER#alice#SIFT#ordered"),
                                "sk",
                                AttributeValue.fromS("ROW#0000000002"))))
            .item();

    // assert
    assertThat(storedRows).extracting(SiftRowItem::getPosition).containsExactly(1, 2, 10, 100);
    assertThat(storedRows)
        .extracting(SiftRowItem::getName)
        .containsExactly("Opt", "Opt", "Island", "Sol Ring");
    assertThat(storedRows)
        .extracting(SiftRowItem::getExternalId)
        .containsExactly("opaque/id", "opaque/id", "island/id", "another/id");
    assertThat(storedRows)
        .extracting(SiftRowItem::getPurchasePrice)
        .containsExactly("0.0100", null, "0.25", "10.00");
    assertThat(rawRow)
        .containsEntry("user", AttributeValue.fromS("alice"))
        .containsEntry("sift_id", AttributeValue.fromS("ordered"))
        .containsEntry("position", AttributeValue.fromN("1"))
        .containsEntry("name", AttributeValue.fromS("Opt"))
        .containsEntry("set_code", AttributeValue.fromS("dom"))
        .containsEntry("set_name", AttributeValue.fromS("Dominaria"))
        .containsEntry("collector_number", AttributeValue.fromS("60"))
        .containsEntry("finish", AttributeValue.fromS("normal"))
        .containsEntry("external_id", AttributeValue.fromS("opaque/id"))
        .containsEntry("purchase_price", AttributeValue.fromS("0.0100"))
        .doesNotContainKeys("image_urls", "decision");
    assertThat(rawUnpricedRow).doesNotContainKey("purchase_price");
    assertThat(readRepository.getSift("alice", "ordered")).isNull();
  }

  @Test
  public void findRowsShouldReadEveryQueryPageWhenRowsExceedOnePage() {
    // arrange
    var rows = new ArrayList<SiftRowItem>();
    var longName = "n".repeat(2_000);
    for (int position = 600; position >= 1; position--) {
      rows.add(
          SiftRowItem.create(
              "alice",
              "many",
              position,
              longName + position,
              "dom",
              "Dominaria",
              "60",
              "normal",
              "opaque/id",
              "0.01"));
    }
    mutationRepository.createRows(rows);

    // act
    var firstQueryPage =
        dynamoDbClient.query(
            request ->
                request
                    .tableName(TABLE_NAME)
                    .consistentRead(true)
                    .keyConditionExpression("pk = :pk")
                    .expressionAttributeValues(
                        Map.of(":pk", AttributeValue.fromS("USER#alice#SIFT#many"))));
    var storedRows = readRepository.findRows("alice", "many");

    // assert
    assertThat(firstQueryPage.lastEvaluatedKey()).isNotEmpty();
    assertThat(firstQueryPage.items()).hasSizeLessThan(600);
    assertThat(storedRows)
        .extracting(SiftRowItem::getPosition)
        .containsExactlyElementsOf(IntStream.rangeClosed(1, 600).boxed().toList());
  }

  @Test
  public void findSiftsShouldReturnNewestFirstWithContinuationWhenHistoryHasMultiplePages() {
    // arrange
    for (int index = 1; index <= 3; index++) {
      siftTable.putItem(
          SiftItem.create(
              "alice",
              "mtg",
              "sift-" + index,
              index + ".csv",
              index,
              "0.25",
              "USD",
              Instant.ofEpochSecond(1_700_000_000L + index)));
    }
    siftTable.putItem(
        SiftItem.create(
            "bob",
            "mtg",
            "sift-4",
            "other.csv",
            4,
            "0.25",
            "USD",
            Instant.ofEpochSecond(1_700_000_004L)));
    dynamoDbClient.putItem(
        request ->
            request
                .tableName(TABLE_NAME)
                .item(
                    Map.of(
                        "pk",
                        AttributeValue.fromS("USER#alice"),
                        "sk",
                        AttributeValue.fromS("OTHER#record"))));
    var objectMapper = new ObjectMapper();

    // act
    var firstPage = readRepository.findSifts("alice", 2, null);
    var continuation = Continuations.encode(firstPage.lastEvaluatedKey(), objectMapper);
    var secondPage =
        readRepository.findSifts("alice", 2, Continuations.decode(continuation, objectMapper));

    // assert
    assertThat(firstPage.items())
        .extracting(SiftItem::getSiftId)
        .containsExactly("sift-3", "sift-2");
    assertThat(firstPage.items().get(0).getFilename()).isEqualTo("3.csv");
    assertThat(continuation).isNotBlank();
    assertThat(secondPage.items()).extracting(SiftItem::getSiftId).containsExactly("sift-1");
    assertThat(secondPage.lastEvaluatedKey()).isNullOrEmpty();
  }

  @Test
  public void getRecordsShouldIsolateUsersAndSiftsWhenIdentifiersAreShared() {
    // arrange
    var createdAt = Instant.ofEpochSecond(1_700_000_000L);
    mutationRepository.createSift(
        SiftItem.create("alice", "mtg", "shared", null, 1, "0.25", "USD", createdAt),
        CreateSiftOperationItem.create("alice", "shared-operation", "shared"));
    mutationRepository.createSift(
        SiftItem.create("bob", "mtg", "shared", null, 1, "0.25", "USD", createdAt),
        CreateSiftOperationItem.create("bob", "shared-operation", "shared"));
    mutationRepository.createSift(
        SiftItem.create("alice", "mtg", "other", null, 1, "0.25", "USD", createdAt),
        CreateSiftOperationItem.create("alice", "other-operation", "other"));
    mutationRepository.createRows(
        List.of(
            SiftRowItem.create(
                "alice", "shared", 1, "Opt", "dom", "Dominaria", "60", "normal", "opt/id", "0.25"),
            SiftRowItem.create(
                "bob",
                "shared",
                1,
                "Island",
                "dom",
                "Dominaria",
                "254",
                "normal",
                "island/id",
                null),
            SiftRowItem.create(
                "alice",
                "other",
                1,
                "Sol Ring",
                "cmr",
                "Commander Legends",
                "472",
                "foil",
                "sol-ring/id",
                "1.00")));

    // act
    var aliceSift = readRepository.getSift("alice", "shared");
    var bobSift = readRepository.getSift("bob", "shared");
    var aliceOperation = readRepository.getCreateSiftOperation("alice", "shared-operation");
    var bobOperation = readRepository.getCreateSiftOperation("bob", "shared-operation");
    var aliceRows = readRepository.findRows("alice", "shared");
    var bobRows = readRepository.findRows("bob", "shared");
    var otherRows = readRepository.findRows("alice", "other");

    // assert
    assertThat(aliceSift.getUser()).isEqualTo("alice");
    assertThat(bobSift.getUser()).isEqualTo("bob");
    assertThat(aliceOperation.getUser()).isEqualTo("alice");
    assertThat(bobOperation.getUser()).isEqualTo("bob");
    assertThat(aliceRows).extracting(SiftRowItem::getName).containsExactly("Opt");
    assertThat(bobRows).extracting(SiftRowItem::getName).containsExactly("Island");
    assertThat(otherRows).extracting(SiftRowItem::getName).containsExactly("Sol Ring");
    assertThat(readRepository.getSift("charlie", "shared")).isNull();
    assertThat(readRepository.getCreateSiftOperation("charlie", "shared-operation")).isNull();
    assertThat(readRepository.findRows("charlie", "shared")).isEmpty();
  }

  @Test
  public void findRecordsShouldReturnEmptyResultsWhenRecordsAreAbsent() {
    // arrange / act
    var sift = readRepository.getSift("absent", "missing");
    var operation = readRepository.getCreateSiftOperation("absent", "missing");
    var rows = readRepository.findRows("absent", "missing");
    var history = readRepository.findSifts("absent", 20, null);

    // assert
    assertThat(sift).isNull();
    assertThat(operation).isNull();
    assertThat(rows).isEmpty();
    assertThat(history.items()).isEmpty();
    assertThat(history.lastEvaluatedKey()).isNullOrEmpty();
  }

  @Test
  public void createSiftShouldRejectBothWritesWhenParentAlreadyExists() {
    // arrange
    var createdAt = Instant.ofEpochSecond(1_700_000_000L);
    mutationRepository.createSift(
        SiftItem.create("alice", "mtg", "existing", "original.csv", 1, "0.25", "USD", createdAt),
        CreateSiftOperationItem.create("alice", "original-operation", "existing"));
    var replacement =
        SiftItem.create("alice", "mtg", "existing", "replacement.csv", 2, "1.00", "USD", createdAt);
    var newOperation = CreateSiftOperationItem.create("alice", "new-operation", "existing");

    // act / assert
    assertThatThrownBy(() -> mutationRepository.createSift(replacement, newOperation))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(readRepository.getSift("alice", "existing").getFilename()).isEqualTo("original.csv");
    assertThat(readRepository.getSift("alice", "existing").getPriceThreshold()).isEqualTo("0.25");
    assertThat(readRepository.getCreateSiftOperation("alice", "new-operation")).isNull();
    assertThat(readRepository.getCreateSiftOperation("alice", "original-operation").getSiftId())
        .isEqualTo("existing");
  }

  @Test
  public void createSiftShouldRejectBothWritesWhenOperationAlreadyExists() {
    // arrange
    var createdAt = Instant.ofEpochSecond(1_700_000_000L);
    mutationRepository.createSift(
        SiftItem.create("alice", "mtg", "original", "original.csv", 1, "0.25", "USD", createdAt),
        CreateSiftOperationItem.create("alice", "same-operation", "original"));
    var newSift = SiftItem.create("alice", "mtg", "replacement", null, 2, "1.00", "USD", createdAt);
    var replacementOperation =
        CreateSiftOperationItem.create("alice", "same-operation", "replacement");

    // act / assert
    assertThatThrownBy(() -> mutationRepository.createSift(newSift, replacementOperation))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(readRepository.getSift("alice", "replacement")).isNull();
    assertThat(readRepository.getSift("alice", "original").getFilename()).isEqualTo("original.csv");
    assertThat(readRepository.getCreateSiftOperation("alice", "same-operation").getSiftId())
        .isEqualTo("original");
  }
}
