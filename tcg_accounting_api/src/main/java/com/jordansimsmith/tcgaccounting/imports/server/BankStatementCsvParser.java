package com.jordansimsmith.tcgaccounting.imports.server;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvParser;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class BankStatementCsvParser {
  public static final int DEFAULT_MAX_SOURCE_BYTES = 1024 * 1024;
  public static final int DEFAULT_MAX_TRANSACTION_ROWS = 5000;

  private static final CsvSchema SCHEMA =
      CsvSchema.builder()
          .addColumn("Date")
          .addColumn("Unique Id")
          .addColumn("Tran Type")
          .addColumn("Cheque Number")
          .addColumn("Payee")
          .addColumn("Memo")
          .addColumn("Amount")
          .setUseHeader(true)
          .setStrictHeaders(true)
          .build();
  private static final List<String> INFORMATION_PREFIXES =
      List.of(
          "Created date / time : ", "From date ", "To date ", "Avail Bal : ", "Ledger Balance : ");
  private static final Pattern ACCOUNT =
      Pattern.compile(
          "Bank ([0-9]{2}); Branch ([0-9]{4}); Account ([0-9]{7})-([0-9]{2,3}) \\([^\\r\\n]+\\)");
  private static final Pattern TRANSACTION_ID = Pattern.compile("[0-9]{10}");
  private static final Pattern AMOUNT = Pattern.compile("[+-]?[0-9]+(?:\\.[0-9]+)?");
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("uuuu/MM/dd").withResolverStyle(ResolverStyle.STRICT);

  private final int maxSourceBytes;
  private final int maxTransactionRows;
  private final CsvMapper mapper =
      new CsvMapper()
          .enable(CsvParser.Feature.SKIP_EMPTY_LINES)
          .enable(CsvParser.Feature.FAIL_ON_MISSING_COLUMNS);

  private record BankStatementRow(
      @JsonProperty("Date") String date,
      @JsonProperty("Unique Id") String bankTransactionId,
      @JsonProperty("Tran Type") String transactionType,
      @JsonProperty("Cheque Number") String chequeNumber,
      @JsonProperty("Payee") String payee,
      @JsonProperty("Memo") String memo,
      @JsonProperty("Amount") String amount) {}

  private record BankStatementPreamble(String bankAccount, int lineCount) {}

  public BankStatementCsvParser(int maxSourceBytes, int maxTransactionRows) {
    this.maxSourceBytes = maxSourceBytes;
    this.maxTransactionRows = maxTransactionRows;
  }

  public ParsedBankStatement parse(String csv) {
    try {
      return doParse(csv);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private ParsedBankStatement doParse(String csv) throws IOException {
    var content = getContent(csv);
    try (var reader = new BufferedReader(new StringReader(content))) {
      var preamble = parsePreamble(reader, content.length() + 1);
      var transactions = parseTransactions(reader, preamble.lineCount());
      return new ParsedBankStatement(preamble.bankAccount(), transactions);
    }
  }

  private String getContent(String csv) {
    if (csv.getBytes(StandardCharsets.UTF_8).length > maxSourceBytes) {
      throw new IllegalArgumentException("CSV exceeds the source byte limit");
    }
    var content = csv.startsWith("\ufeff") ? csv.substring(1) : csv;
    if (content.isBlank()) {
      throw new IllegalArgumentException("CSV is empty");
    }

    return content;
  }

  private static BankStatementPreamble parsePreamble(BufferedReader reader, int readAheadLimit)
      throws IOException {
    String bankAccount = null;
    var sourceRowNumber = 0;
    while (true) {
      reader.mark(readAheadLimit);
      var line = reader.readLine();
      if (line == null) {
        throw new IllegalArgumentException("statement header is missing");
      }
      sourceRowNumber++;
      if (line.isBlank() || INFORMATION_PREFIXES.stream().anyMatch(line::startsWith)) {
        continue;
      }
      if (line.startsWith("Bank ")) {
        if (bankAccount != null) {
          throw new IllegalArgumentException(
              "row " + sourceRowNumber + ": bank account metadata is repeated");
        }
        bankAccount = parseBankAccount(line, sourceRowNumber);
        continue;
      }
      var validatedAccount = validateHeader(line, bankAccount, sourceRowNumber);
      reader.reset();
      return new BankStatementPreamble(validatedAccount, sourceRowNumber - 1);
    }
  }

  private static String parseBankAccount(String line, int sourceRowNumber) {
    var account = ACCOUNT.matcher(line);
    if (!account.matches()) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": invalid bank account metadata");
    }
    return String.join("-", account.group(1), account.group(2), account.group(3), account.group(4));
  }

  private static String validateHeader(
      String line, @Nullable String bankAccount, int sourceRowNumber) {
    if (!line.contains(",")) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": unsupported statement metadata or header");
    }
    if (bankAccount == null) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": bank account metadata is missing");
    }
    return bankAccount;
  }

  private List<BankStatementTransaction> parseTransactions(
      BufferedReader reader, int preambleLineCount) throws IOException {
    var transactions = new ArrayList<BankStatementTransaction>();
    try (var rows =
        mapper
            .readerFor(BankStatementRow.class)
            .with(SCHEMA)
            .<BankStatementRow>readValues(reader)) {
      while (rows.hasNextValue()) {
        var sourceRowNumber = preambleLineCount + rows.getParser().currentLocation().getLineNr();
        if (transactions.size() >= maxTransactionRows) {
          throw new IllegalArgumentException(
              "row " + sourceRowNumber + ": CSV exceeds the transaction row limit");
        }
        transactions.add(parseTransaction(rows.nextValue(), sourceRowNumber));
      }
    } catch (JsonProcessingException e) {
      var lineNumber = e.getLocation().getLineNr();
      var reason = lineNumber == 1 ? "unsupported statement header" : "invalid CSV";
      throw new IllegalArgumentException("row " + (preambleLineCount + lineNumber) + ": " + reason);
    }
    if (transactions.isEmpty()) {
      throw new IllegalArgumentException("CSV contains no transactions");
    }
    return List.copyOf(transactions);
  }

  private static BankStatementTransaction parseTransaction(
      BankStatementRow row, int sourceRowNumber) {
    return new BankStatementTransaction(
        sourceRowNumber,
        parseDate(row.date(), sourceRowNumber),
        parseBankTransactionId(row.bankTransactionId(), sourceRowNumber),
        row.transactionType(),
        row.chequeNumber(),
        row.payee(),
        row.memo(),
        parseAmount(row.amount(), sourceRowNumber));
  }

  private static LocalDate parseDate(String date, int sourceRowNumber) {
    try {
      return LocalDate.parse(date, DATE);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": Date must be a valid yyyy/MM/dd date");
    }
  }

  private static String parseBankTransactionId(String bankTransactionId, int sourceRowNumber) {
    if (!TRANSACTION_ID.matcher(bankTransactionId).matches()) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": Unique Id must contain ten digits");
    }
    return bankTransactionId;
  }

  private static BigDecimal parseAmount(String amount, int sourceRowNumber) {
    if (!AMOUNT.matcher(amount).matches()) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": Amount must be a decimal NZD amount");
    }
    try {
      return new BigDecimal(amount).setScale(2, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException e) {
      throw new IllegalArgumentException(
          "row " + sourceRowNumber + ": Amount must not contain fractional cents");
    }
  }
}
