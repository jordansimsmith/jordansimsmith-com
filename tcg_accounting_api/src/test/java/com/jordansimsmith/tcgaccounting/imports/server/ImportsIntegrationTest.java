package com.jordansimsmith.tcgaccounting.imports.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.queue.FakeQueueClient;
import com.jordansimsmith.s3.S3Container;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsRequest;
import com.jordansimsmith.tcgaccounting.accounts.server.AccountsModule;
import com.jordansimsmith.tcgaccounting.accounts.server.AccountsRepository;
import com.jordansimsmith.tcgaccounting.accounts.server.FinancialYearItem;
import com.jordansimsmith.tcgaccounting.accounts.server.FindTransactionsService;
import com.jordansimsmith.tcgaccounting.accounts.server.TransactionIds;
import com.jordansimsmith.tcgaccounting.accounts.server.TransactionItem;
import com.jordansimsmith.tcgaccounting.accounts.server.TransactionsRepository;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.ImportStatus;
import com.jordansimsmith.tcgaccounting.imports.worker.ImportsWorkerHandler;
import com.jordansimsmith.time.FakeClock;
import com.jordansimsmith.ulid.FakeUlidGenerator;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Testcontainers
@NullMarked
public class ImportsIntegrationTest {
  @Container private static final DynamoDbContainer DATABASE = new DynamoDbContainer();
  @Container private static final S3Container STORAGE = new S3Container();
  private static final String ACCOUNT = "12-0001-0000123-00";
  private static final String HEADER =
      """
      Created date / time : 09 December 2026 / 13:44:50
      Bank 12; Branch 0001; Account 0000123-00 (Everyday)
      From date 20260701
      To date 20261209
      Avail Bal : 10.00 as of 20261209
      Ledger Balance : 10.00 as of 20261209
      Date,Unique Id,Tran Type,Cheque Number,Payee,Memo,Amount
      """;
  private final RequestContext ctx = new RequestContext("jordan");
  private DynamoDbClient database;
  private S3Client storage;
  private String tableName;
  private ImportsRepository repository;
  private DynamoDbTable<ImportItem> importTable;
  private DynamoDbTable<ImportSettingsItem> settingsTable;
  private DynamoDbTable<TransactionItem> transactionTable;
  private TransactionsRepository transactionRepository;
  private FindImportRowsService findRows;
  private FindImportsService findImports;
  private ImportSourceStore sources;
  private FakeQueueClient<ImportMessage> queue;
  private CreateImportService create;
  private ProcessImportMessageHandler process;
  private FakeClock clock;

  @BeforeEach
  public void setUp() {
    database =
        DynamoDbClient.builder()
            .endpointOverride(DATABASE.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    storage =
        S3Client.builder()
            .endpointOverride(STORAGE.getEndpoint())
            .region(Region.US_EAST_1)
            .forcePathStyle(true)
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
            .build();
    tableName = "imports_" + UUID.randomUUID().toString().replace("-", "");
    var enhanced = DynamoDbEnhancedClient.builder().dynamoDbClient(database).build();
    var table = enhanced.table(tableName, TableSchema.fromBean(FinancialYearItem.class));
    DynamoDbUtils.createTable(database, table);
    storage.createBucket(b -> b.bucket(tableName.replace('_', '-')));
    importTable = enhanced.table(tableName, TableSchema.fromBean(ImportItem.class));
    transactionTable = enhanced.table(tableName, TableSchema.fromBean(TransactionItem.class));
    transactionRepository = new TransactionsRepository(database, transactionTable);
    settingsTable = enhanced.table(tableName, TableSchema.fromBean(ImportSettingsItem.class));
    settingsTable.putItem(ImportSettingsItem.create(ctx.user(), null, null, "2026080302"));
    settingsTable.putItem(ImportSettingsItem.create("other", null, null, "2026080302"));
    repository =
        new ImportsRepository(
            database,
            importTable,
            enhanced.table(tableName, TableSchema.fromBean(ImportRowItem.class)),
            settingsTable);
    findRows = new FindImportRowsService(repository, new ObjectMapper());
    findImports = new FindImportsService(repository, new ObjectMapper());
    sources = new ImportSourceStore(storage, tableName.replace('_', '-'));
    queue = new FakeQueueClient<>();
    clock = new FakeClock();
    clock.setTime(Instant.parse("2026-12-09T00:00:00Z"));
    create = new CreateImportService(repository, sources, queue, new FakeUlidGenerator(), clock);
    var accounts =
        new AccountsModule()
            .accountsService(new AccountsRepository(table), clock, transactionRepository);
    process =
        new ProcessImportMessageHandler(
            repository,
            sources,
            accounts,
            new BankStatementCsvParser(
                BankStatementCsvParser.DEFAULT_MAX_SOURCE_BYTES,
                BankStatementCsvParser.DEFAULT_MAX_TRANSACTION_ROWS),
            clock);
  }

  @AfterEach
  public void tearDown() {
    database.close();
    storage.close();
  }

  @Test
  public void createImportShouldRetainSourceAndRejectRepeatedUploads() throws Exception {
    // arrange
    var source = HEADER + row("2026/08/03", "2026080302", "100.00");
    // act
    var created = create.createImport(ctx, new CreateImportRequest("bank.csv", source));
    // assert
    assertThatThrownBy(
            () -> create.createImport(ctx, new CreateImportRequest("another.csv", source)))
        .isInstanceOf(TransactionCanceledException.class);
    assertThat(sources.get(ctx.user(), created.importId()))
        .isEqualTo(source.getBytes(StandardCharsets.UTF_8));
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getFilename())
        .isEqualTo("bank.csv");
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getStatus())
        .isEqualTo("queued");
    assertThatThrownBy(
            () ->
                sources.create(
                    ctx.user(), created.importId(), "replacement".getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(S3Exception.class);
    assertThat(queue.getSends()).hasSize(1);
    assertThat(queue.getSends().getFirst().messageGroupId()).isEqualTo(ctx.user());
    assertThat(queue.getSends().getFirst().messageDeduplicationId())
        .isEqualTo(created.importId() + "#process");
    assertThatThrownBy(
            () -> create.createImport(ctx, new CreateImportRequest("bank.csv", source + "\n")))
        .isInstanceOf(TransactionCanceledException.class);
    assertThatThrownBy(() -> create.createImport(ctx, new CreateImportRequest("bank.csv", source)))
        .isInstanceOf(TransactionCanceledException.class);
    assertThatThrownBy(
            () ->
                findRows.findImportRows(
                    ctx, new FindImportRowsRequest(created.importId(), null, null)))
        .isInstanceOf(ConflictException.class);
  }

  @Test
  public void createImportShouldValidateOnlyEnvelopeBeforeWorkerProcessesCsv() throws Exception {
    // arrange
    var source = "not a bank CSV";
    // act
    var created = create.createImport(ctx, new CreateImportRequest("bad.csv", source));
    // assert
    assertThatThrownBy(() -> process.handleMessage(ctx, queue.getMessages().getFirst()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getStatus())
        .isEqualTo("processing");
    assertThat(findImports.findImports(ctx, new FindImportsRequest(null, null)).activeImportId())
        .isEqualTo(created.importId());
    assertThatThrownBy(
            () ->
                create.createImport(
                    new RequestContext("other"), new CreateImportRequest("bank.csv", "")))
        .isInstanceOf(BadRequestException.class);
    assertThatThrownBy(
            () ->
                create.createImport(
                    new RequestContext("other"),
                    new CreateImportRequest("bank.csv", "x".repeat(1024 * 1024 + 1))))
        .isInstanceOf(BadRequestException.class);
  }

  @Test
  public void processShouldDeduplicateExcludeAndAssignFinancialYearsWithoutPublishing()
      throws Exception {
    // arrange
    var source =
        HEADER
            + row("2026/08/02", "2026080201", "1")
            + row("2026/08/03", "2026080301", "2")
            + row("2026/08/03", "2026080302", "100")
            + row("2026/08/03", "2026080302", "100.00")
            + row("2027/03/31", "2027033101", "3")
            + row("2027/04/01", "2027040101", "4");
    var created = create.createImport(ctx, new CreateImportRequest("bank.csv", source));
    // act
    process.handleMessage(ctx, queue.getMessages().getFirst());
    process.handleMessage(ctx, queue.getMessages().getFirst());
    var metadata = Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()));
    var rows =
        findRows
            .findImportRows(ctx, new FindImportRowsRequest(created.importId(), 100, null))
            .rows();
    // assert
    assertThat(metadata.getStatus()).isEqualTo("review");
    assertThat(metadata.getSourceRowCount()).isEqualTo(6);
    assertThat(metadata.getDuplicateRowCount()).isEqualTo(1);
    assertThat(metadata.getExcludedRowCount()).isEqualTo(2);
    assertThat(metadata.getNewRowCount()).isEqualTo(3);
    assertThat(metadata.getWrittenRowCount()).isEqualTo(3);
    assertThat(rows).extracting(value -> value.financialYear()).containsExactly(2028, 2027, 2027);
    assertThat(rows)
        .allSatisfy(
            value -> {
              assertThat(value.category()).isEqualTo("unclassified");
              assertThat(value.version()).isEqualTo(1);
            });
    assertThat(
            database
                .query(
                    b ->
                        b.tableName(tableName)
                            .keyConditionExpression("pk = :pk")
                            .expressionAttributeValues(
                                Map.of(":pk", AttributeValue.fromS("USER#jordan#ACCOUNTS"))))
                .items())
        .isEmpty();
  }

  @Test
  public void processShouldUseConfiguredCutoffTransactionId() throws Exception {
    // arrange
    settingsTable.putItem(ImportSettingsItem.create(ctx.user(), null, null, "2026090102"));
    var created =
        create.createImport(
            ctx,
            new CreateImportRequest(
                "bank.csv",
                HEADER
                    + row("2026/08/03", "2026080302", "1000")
                    + row("2026/09/01", "2026090101", "10")
                    + row("2026/09/01", "2026090102", "20")
                    + row("2026/09/02", "2026090201", "30")));

    // act
    process.handleMessage(ctx, queue.getMessages().getFirst());

    // assert
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getExcludedRowCount())
        .isEqualTo(2);
    assertThat(
            findRows
                .findImportRows(ctx, new FindImportRowsRequest(created.importId(), null, null))
                .rows())
        .extracting(value -> value.bankTransactionId())
        .containsExactly("2026090201", "2026090102");
    var settings = Objects.requireNonNull(repository.getSettings(ctx.user()));
    assertThat(settings.getCutoffTransactionId()).isEqualTo("2026090102");
    assertThat(settings.getBankAccount()).isEqualTo(ACCOUNT);
    assertThat(settings.getActiveImportId()).isEqualTo(created.importId());
  }

  @Test
  public void createImportShouldRequireConfiguredSettings() {
    // arrange
    var request = new CreateImportRequest("bank.csv", HEADER);

    // act / assert
    assertThatThrownBy(() -> create.createImport(new RequestContext("unconfigured"), request))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Import settings not found");
    assertThat(repository.getSettings("unconfigured")).isNull();
    assertThat(queue.getMessages()).isEmpty();
  }

  @Test
  public void processShouldSkipExistingTransactionIdentities() throws Exception {
    // arrange
    seedTransaction("2026090101", "10.00");
    var created =
        create.createImport(
            ctx,
            new CreateImportRequest(
                "bank.csv",
                HEADER
                    + row("2026/09/01", "2026090101", "10")
                    + row("2026/09/01", "2026090102", "20")));
    // act
    process.handleMessage(ctx, queue.getMessages().getFirst());
    // assert
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getDuplicateRowCount())
        .isEqualTo(1);
    assertThat(
            findRows
                .findImportRows(ctx, new FindImportRowsRequest(created.importId(), null, null))
                .rows())
        .extracting(value -> value.bankTransactionId())
        .containsExactly("2026090102");
    assertThat(
            transactionRepository.findTransactions(
                "other", List.of(TransactionIds.format(ACCOUNT, "2026090101"))))
        .isEmpty();
  }

  @Test
  public void processShouldRejectConflictingPublishedAndSourceIdentities() throws Exception {
    // arrange
    seedTransaction("2026090101", "10");
    create.createImport(
        ctx, new CreateImportRequest("bank.csv", HEADER + row("2026/09/01", "2026090101", "11")));
    var other = new RequestContext("other");
    create.createImport(
        other,
        new CreateImportRequest(
            "bank.csv",
            HEADER + row("2026/08/02", "2026080201", "1") + row("2026/08/02", "2026080201", "2")));
    // act / assert
    assertThatThrownBy(() -> process.handleMessage(ctx, queue.getMessages().get(0)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("published");
    assertThatThrownBy(() -> process.handleMessage(other, queue.getMessages().get(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("source");
  }

  @Test
  public void processShouldBindOneBankAccountAndKeepReservationForReview() throws Exception {
    // arrange
    repository.bindBankAccount(
        ImportSettingsItem.create(ctx.user(), "98-0001-0000123-00", null, "2026080302"));
    var created =
        create.createImport(
            ctx,
            new CreateImportRequest("bank.csv", HEADER + row("2026/08/03", "2026080302", "1")));
    // act / assert
    assertThatThrownBy(() -> process.handleMessage(ctx, queue.getMessages().getFirst()))
        .isInstanceOf(ConditionalCheckFailedException.class);
    assertThat(Objects.requireNonNull(repository.getSettings(ctx.user())).getActiveImportId())
        .isEqualTo(created.importId());
    assertThat(Objects.requireNonNull(repository.getSettings(ctx.user())).getBankAccount())
        .isEqualTo("98-0001-0000123-00");
  }

  @Test
  public void processShouldCompleteZeroRowsAndAllowPartialStatementsWithoutOpeningFloat()
      throws Exception {
    // arrange
    var empty =
        create.createImport(
            ctx,
            new CreateImportRequest("bank.csv", HEADER + row("2026/08/02", "2026080201", "1")));
    var other = new RequestContext("other");
    var partial =
        create.createImport(
            other,
            new CreateImportRequest("bank.csv", HEADER + row("2026/12/01", "2026120101", "2")));
    // act
    process.handleMessage(ctx, queue.getMessages().get(0));
    process.handleMessage(other, queue.getMessages().get(1));
    // assert
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), empty.importId())).getStatus())
        .isEqualTo("review");
    assertThat(
            findRows
                .findImportRows(ctx, new FindImportRowsRequest(empty.importId(), null, null))
                .rows())
        .isEmpty();
    assertThat(
            Objects.requireNonNull(repository.getImport(other.user(), partial.importId()))
                .getNewRowCount())
        .isEqualTo(1);
  }

  @Test
  public void processShouldResumePartialRowWritesAndRejectCheckpointUpdatesAfterReview()
      throws Exception {
    // arrange
    var source = new StringBuilder(HEADER);
    for (int i = 1; i <= 125; i++) {
      source.append(row("2026/09/01", "202609%04d".formatted(i), "1"));
    }
    var created = create.createImport(ctx, new CreateImportRequest("bank.csv", source.toString()));
    var processing = Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()));
    processing.setStatus("processing");
    processing.setUpdatedAt(clock.now().getEpochSecond());
    repository.updateStatus(processing, "queued");
    var transactions =
        new BankStatementCsvParser(1024 * 1024, 5000).parse(source.toString()).transactions();
    var rows =
        transactions.stream()
            .sorted((a, b) -> b.bankTransactionId().compareTo(a.bankTransactionId()))
            .limit(75)
            .map(
                value ->
                    ImportRowItem.create(
                        ctx.user(),
                        created.importId(),
                        value.date() + "#" + value.bankTransactionId(),
                        value.sourceRowNumber(),
                        value.bankTransactionId(),
                        value.date().toString(),
                        2027,
                        value.transactionType(),
                        value.chequeNumber(),
                        value.payee(),
                        value.memo(),
                        value.amount().toPlainString(),
                        "unclassified",
                        1))
            .toList();
    var checkpoint =
        ImportItem.create(
            ctx.user(),
            created.importId(),
            "bank.csv",
            source.toString().getBytes(StandardCharsets.UTF_8).length,
            ACCOUNT,
            "processing",
            125,
            0,
            0,
            125,
            50,
            clock.now().getEpochSecond(),
            clock.now().getEpochSecond());
    for (var row : rows.subList(0, 50)) {
      repository.create(row);
    }
    repository.update(checkpoint, 0);
    for (var row : rows.subList(50, 75)) {
      repository.create(row);
    }
    assertThatThrownBy(
            () ->
                findRows.findImportRows(
                    ctx, new FindImportRowsRequest(created.importId(), null, null)))
        .isInstanceOf(ConflictException.class);
    // act
    process.handleMessage(ctx, queue.getMessages().getFirst());
    var page =
        findRows.findImportRows(ctx, new FindImportRowsRequest(created.importId(), 100, null));
    var next =
        findRows.findImportRows(
            ctx, new FindImportRowsRequest(created.importId(), 100, page.nextContinuation()));
    // assert
    assertThat(page.rows()).hasSize(100);
    assertThat(next.rows()).hasSize(25);
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getWrittenRowCount())
        .isEqualTo(125);
    assertThatThrownBy(() -> repository.update(checkpoint, 50))
        .isInstanceOf(ConditionalCheckFailedException.class);
    assertThatThrownBy(
            () ->
                findRows.findImportRows(
                    new RequestContext("other"),
                    new FindImportRowsRequest(created.importId(), 100, page.nextContinuation())))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  public void createShouldAdmitExactlyOneConcurrentUpload()
      throws ExecutionException, InterruptedException, ServiceException {
    // arrange
    var source = HEADER + row("2026/08/03", "2026080302", "1");
    var request = new CreateImportRequest("bank.csv", source);

    // act
    try (var executor = Executors.newFixedThreadPool(4)) {
      var futures = new ArrayList<Future<Boolean>>();
      for (int i = 0; i < 4; i++) {
        futures.add(
            executor.submit(
                () -> {
                  try {
                    create.createImport(ctx, request);
                    return true;
                  } catch (TransactionCanceledException e) {
                    return false;
                  }
                }));
      }
      var successes = new ArrayList<Boolean>();
      for (var future : futures) {
        successes.add(future.get());
      }

      // assert
      assertThat(successes).filteredOn(value -> value).hasSize(1);
      assertThat(queue.getMessages()).hasSize(1);
      assertThat(findImports.findImports(ctx, new FindImportsRequest(null, null)).imports())
          .hasSize(1);
    }
  }

  @Test
  public void workerShouldDecodeProcessMessagesAndPropagateValidationFailuresWithCause()
      throws Exception {
    // arrange
    var mapper = new ObjectMapper();
    var worker = new ImportsWorkerHandler(mapper, process);
    var created = create.createImport(ctx, new CreateImportRequest("invalid.csv", "invalid"));
    var record = new SQSEvent.SQSMessage();
    record.setBody(mapper.writeValueAsString(queue.getMessages().getFirst()));
    var event = new SQSEvent();
    event.setRecords(List.of(record));
    // act / assert
    assertThatThrownBy(() -> worker.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(IllegalArgumentException.class);
    assertThat(
            Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()))
                .getStatus())
        .isEqualTo("processing");
    event.setRecords(List.of(record, record));
    assertThatThrownBy(() -> worker.handleRequest(event, null))
        .hasCauseInstanceOf(IllegalArgumentException.class);
    record.setBody("{\"user\":\"jordan\",\"import_id\":\"missing\",\"type\":\"UNKNOWN\"}");
    event.setRecords(List.of(record));
    assertThatThrownBy(() -> worker.handleRequest(event, null))
        .hasCauseInstanceOf(InvalidFormatException.class);
  }

  @Test
  public void findImportsShouldPaginateNewestFirst() throws Exception {
    // arrange
    for (var id : List.of("01", "02", "03")) {
      var item =
          ImportItem.create(
              ctx.user(), id, id + ".csv", 1, null, "uploading", null, null, null, null, 0, 1L, 1L);
      importTable.putItem(item);
    }
    // act
    var first = findImports.findImports(ctx, new FindImportsRequest(2, null));
    var second = findImports.findImports(ctx, new FindImportsRequest(2, first.nextContinuation()));
    // assert
    assertThat(first.imports()).extracting(value -> value.importId()).containsExactly("03", "02");
    assertThat(second.imports()).extracting(value -> value.importId()).containsExactly("01");
    assertThat(second.nextContinuation()).isNull();
    assertThatThrownBy(() -> findImports.findImports(ctx, new FindImportsRequest(101, null)))
        .isInstanceOf(BadRequestException.class);
    assertThatThrownBy(
            () -> findImports.findImports(ctx, new FindImportsRequest(null, "malformed")))
        .isInstanceOf(RuntimeException.class)
        .hasMessage("failed to decode continuation token");
  }

  @Test
  public void accountsLookupShouldAcceptAtMostOneHundredRequestedIds() throws Exception {
    // arrange
    var service = new FindTransactionsService(transactionRepository);
    var ids =
        IntStream.rangeClosed(1, 100).mapToObj(value -> "202609%04d".formatted(value)).toList();
    for (var id : ids) {
      seedTransaction(id, "1");
    }
    var tooMany = new ArrayList<>(ids);
    tooMany.add("2026090101");
    var repeatedIds = Collections.nCopies(101, ids.getFirst());

    // act
    var response = service.findTransactions(ctx, new FindTransactionsRequest(ACCOUNT, ids));
    var empty = service.findTransactions(ctx, new FindTransactionsRequest(ACCOUNT, List.of()));

    // assert
    assertThat(response.transactions()).hasSize(100);
    assertThat(empty.transactions()).isEmpty();
    assertThatThrownBy(
            () -> service.findTransactions(ctx, new FindTransactionsRequest(ACCOUNT, tooMany)))
        .isInstanceOf(BadRequestException.class)
        .hasMessageContaining("100");
    assertThatThrownBy(
            () -> service.findTransactions(ctx, new FindTransactionsRequest(ACCOUNT, repeatedIds)))
        .isInstanceOf(BadRequestException.class)
        .hasMessageContaining("100");
  }

  @Test
  public void processShouldFindPublishedDuplicatesAcrossClientRequestPartitions() throws Exception {
    // arrange
    var source = new StringBuilder(HEADER);
    for (int value = 1; value <= 125; value++) {
      source.append(row("2026/09/01", "202609%04d".formatted(value), "1"));
    }
    for (var id : List.of("2026090001", "2026090100", "2026090125")) {
      seedTransaction(id, "1");
    }
    var created = create.createImport(ctx, new CreateImportRequest("bank.csv", source.toString()));

    // act
    process.handleMessage(ctx, queue.getMessages().getFirst());
    var metadata = Objects.requireNonNull(repository.getImport(ctx.user(), created.importId()));

    // assert
    assertThat(metadata.getStatus()).isEqualTo("review");
    assertThat(metadata.getSourceRowCount()).isEqualTo(125);
    assertThat(metadata.getDuplicateRowCount()).isEqualTo(3);
    assertThat(metadata.getNewRowCount()).isEqualTo(122);
    assertThat(metadata.getWrittenRowCount()).isEqualTo(122);
  }

  @Test
  public void readServicesShouldValidateLimitsAndMapPersistedImportMetadata() throws Exception {
    // arrange
    var source = HEADER + row("2026/09/01", "2026090101", "1");
    var created = create.createImport(ctx, new CreateImportRequest("bank.csv", source));
    process.handleMessage(ctx, queue.getMessages().getFirst());
    var get = new GetImportService(repository);

    // act
    var metadata = get.getImport(ctx, new GetImportRequest(created.importId()));
    var first =
        findRows.findImportRows(ctx, new FindImportRowsRequest(created.importId(), 1, null));
    var maximum =
        findRows.findImportRows(ctx, new FindImportRowsRequest(created.importId(), 100, null));

    // assert
    assertThat(metadata.importId()).isEqualTo(created.importId());
    assertThat(metadata.filename()).isEqualTo("bank.csv");
    assertThat(metadata.status()).isEqualTo(ImportStatus.REVIEW);
    assertThat(metadata.bankAccount()).isEqualTo(ACCOUNT);
    assertThat(metadata.sourceByteCount())
        .isEqualTo(source.getBytes(StandardCharsets.UTF_8).length);
    assertThat(metadata.newRowCount()).isEqualTo(1);
    assertThat(metadata.writtenRowCount()).isEqualTo(1);
    assertThat(first.rows()).hasSize(1);
    assertThat(maximum.rows()).containsExactlyElementsOf(first.rows());
    for (var limit : List.of(-1, 0, 101)) {
      assertThatThrownBy(
              () ->
                  findRows.findImportRows(
                      ctx, new FindImportRowsRequest(created.importId(), limit, null)))
          .isInstanceOf(BadRequestException.class)
          .hasMessage("Limit must be between 1 and 100");
      assertThatThrownBy(() -> findImports.findImports(ctx, new FindImportsRequest(limit, null)))
          .isInstanceOf(BadRequestException.class)
          .hasMessage("Limit must be between 1 and 100");
    }
  }

  private String row(String date, String id, String amount) {
    return date + "," + id + ",Transfer,,Cards,memo," + amount + "\n";
  }

  private void seedTransaction(String id, String amount) {
    var transactionId = TransactionIds.format(ACCOUNT, id);
    var transaction =
        TransactionItem.create(
            ctx.user(),
            transactionId,
            ACCOUNT,
            id,
            "2026-09-01",
            "Transfer",
            "",
            "Cards",
            "memo",
            amount);
    transactionTable.putItem(transaction);
  }
}
