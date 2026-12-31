package com.jordansimsmith.tcgaccounting.imports.server;

import com.google.common.collect.Lists;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.Transaction;
import com.jordansimsmith.time.Clock;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NullMarked
public class ProcessImportMessageHandler {
  private static final Logger LOGGER = LoggerFactory.getLogger(ProcessImportMessageHandler.class);
  private final ImportsRepository repository;
  private final ImportSourceStore sources;
  private final AccountsService accounts;
  private final BankStatementCsvParser parser;
  private final Clock clock;

  private record PreparedImport(
      String bankAccount,
      int sourceCount,
      int duplicateCount,
      int excludedCount,
      List<ImportRowItem> rows) {}

  public ProcessImportMessageHandler(
      ImportsRepository repository,
      ImportSourceStore sources,
      AccountsService accounts,
      BankStatementCsvParser parser,
      Clock clock) {
    this.repository = repository;
    this.sources = sources;
    this.accounts = accounts;
    this.parser = parser;
    this.clock = clock;
  }

  public void handleMessage(RequestContext ctx, ImportMessage message) throws ServiceException {
    var metadata = repository.getImport(ctx.user(), message.importId());
    if (metadata == null) {
      throw new NotFoundException("Import not found");
    }
    if (metadata.getStatus().equals("review")) {
      return;
    }
    startProcessing(metadata);
    var prepared = prepare(ctx, metadata, getStatement(ctx, metadata));
    LOGGER.info(
        "import {} prepared: source={}, duplicate={}, excluded={}, new={}",
        metadata.getImportId(),
        prepared.sourceCount(),
        prepared.duplicateCount(),
        prepared.excludedCount(),
        prepared.rows().size());
    writeRows(ctx, metadata, prepared);
  }

  private void startProcessing(ImportItem metadata) {
    if (metadata.getStatus().equals("queued")) {
      metadata.setStatus("processing");
      metadata.setUpdatedAt(clock.now().getEpochSecond());
      repository.updateStatus(metadata, "queued");
      return;
    }
    if (!metadata.getStatus().equals("processing")) {
      throw new IllegalStateException("Import is not queued or processing");
    }
  }

  private ParsedBankStatement getStatement(RequestContext ctx, ImportItem metadata) {
    var source = sources.get(ctx.user(), metadata.getImportId());
    return parser.parse(new String(source, StandardCharsets.UTF_8));
  }

  private PreparedImport prepare(
      RequestContext ctx, ImportItem metadata, ParsedBankStatement statement)
      throws ServiceException {
    var unique = findUniqueTransactions(statement);
    var settings = repository.getSettings(ctx.user());
    if (settings == null) {
      throw new NotFoundException("Import settings not found");
    }
    settings.setBankAccount(statement.bankAccount());
    repository.bindBankAccount(settings);
    var cutoffTransactionId = settings.getCutoffTransactionId();
    var eligible =
        unique.values().stream()
            .filter(
                transaction -> transaction.bankTransactionId().compareTo(cutoffTransactionId) >= 0)
            .toList();
    var published = findPublishedTransactions(ctx, statement.bankAccount(), eligible);
    var rows =
        findNewRows(ctx, metadata.getImportId(), statement.bankAccount(), eligible, published);
    var sourceCount = statement.transactions().size();
    return new PreparedImport(
        statement.bankAccount(),
        sourceCount,
        sourceCount - unique.size() + published.size(),
        unique.size() - eligible.size(),
        rows);
  }

  private Map<String, Transaction> findPublishedTransactions(
      RequestContext ctx, String bankAccount, List<BankStatementTransaction> transactions)
      throws ServiceException {
    var bankTransactionIds =
        transactions.stream().map(BankStatementTransaction::bankTransactionId).toList();
    var published = new ArrayList<Transaction>();
    for (var ids : Lists.partition(bankTransactionIds, 100)) {
      var response = accounts.findTransactions(ctx, new FindTransactionsRequest(bankAccount, ids));
      published.addAll(response.transactions());
    }
    return published.stream()
        .collect(Collectors.toMap(Transaction::bankTransactionId, Function.identity()));
  }

  private Map<String, BankStatementTransaction> findUniqueTransactions(
      ParsedBankStatement statement) {
    var unique = new LinkedHashMap<String, BankStatementTransaction>();
    for (var transaction : statement.transactions()) {
      var previous = unique.putIfAbsent(transaction.bankTransactionId(), transaction);
      if (previous != null
          && !same(
              original(statement.bankAccount(), previous),
              original(statement.bankAccount(), transaction))) {
        throw new IllegalArgumentException(
            "Conflicting source transaction identity at source row "
                + transaction.sourceRowNumber());
      }
    }
    return unique;
  }

  private List<ImportRowItem> findNewRows(
      RequestContext ctx,
      String importId,
      String bankAccount,
      List<BankStatementTransaction> transactions,
      Map<String, Transaction> published) {
    var rows = new ArrayList<ImportRowItem>();
    for (var transaction : transactions) {
      var previous = published.get(transaction.bankTransactionId());
      if (previous == null) {
        rows.add(createRow(ctx, importId, transaction));
      } else if (!same(previous, original(bankAccount, transaction))) {
        throw new IllegalArgumentException(
            "Conflicting published transaction identity at source row "
                + transaction.sourceRowNumber());
      }
    }
    rows.sort(Comparator.comparing(ImportRowItem::getRowId).reversed());
    return List.copyOf(rows);
  }

  private ImportRowItem createRow(
      RequestContext ctx, String importId, BankStatementTransaction transaction) {
    var date = transaction.date();
    var year = date.getMonthValue() >= 4 ? date.getYear() + 1 : date.getYear();
    return ImportRowItem.create(
        ctx.user(),
        importId,
        date + "#" + transaction.bankTransactionId(),
        transaction.sourceRowNumber(),
        transaction.bankTransactionId(),
        date.toString(),
        year,
        transaction.transactionType(),
        transaction.chequeNumber(),
        transaction.payee(),
        transaction.memo(),
        transaction.amount().toPlainString(),
        "unclassified",
        1);
  }

  private void writeRows(RequestContext ctx, ImportItem metadata, PreparedImport prepared) {
    var written = metadata.getWrittenRowCount();
    do {
      var next = Math.min(written + 50, prepared.rows().size());
      var status = next == prepared.rows().size() ? "review" : "processing";
      var checkpoint =
          ImportItem.create(
              ctx.user(),
              metadata.getImportId(),
              metadata.getFilename(),
              metadata.getSourceByteCount(),
              prepared.bankAccount(),
              status,
              prepared.sourceCount(),
              prepared.duplicateCount(),
              prepared.excludedCount(),
              prepared.rows().size(),
              next,
              metadata.getCreatedAt(),
              clock.now().getEpochSecond());
      for (var row : prepared.rows().subList(written, next)) {
        repository.create(row);
      }
      repository.update(checkpoint, written);
      LOGGER.info(
          "import {} checkpoint: written={}, status={}", metadata.getImportId(), next, status);
      written = next;
    } while (written < prepared.rows().size());
  }

  private Transaction original(String account, BankStatementTransaction transaction) {
    return new Transaction(
        account,
        transaction.bankTransactionId(),
        transaction.date().toString(),
        transaction.transactionType(),
        transaction.chequeNumber(),
        transaction.payee(),
        transaction.memo(),
        transaction.amount().toPlainString());
  }

  private boolean same(Transaction first, Transaction second) {
    return first.bankAccount().equals(second.bankAccount())
        && first.bankTransactionId().equals(second.bankTransactionId())
        && first.date().equals(second.date())
        && first.transactionType().equals(second.transactionType())
        && first.chequeNumber().equals(second.chequeNumber())
        && first.payee().equals(second.payee())
        && first.memo().equals(second.memo())
        && new BigDecimal(first.amount()).compareTo(new BigDecimal(second.amount())) == 0;
  }
}
