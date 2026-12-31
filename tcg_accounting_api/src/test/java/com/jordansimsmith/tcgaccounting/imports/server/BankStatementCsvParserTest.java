package com.jordansimsmith.tcgaccounting.imports.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class BankStatementCsvParserTest {
  private static final String PREAMBLE =
      """
      Created date / time : 09 December 2026 / 13:44:50
      Bank 12; Branch 0001; Account 0000123-00 (Everyday)
      From date 20260701
      To date 20261209
      Avail Bal : 10.00 as of 20261209
      Ledger Balance : 10.00 as of 20261209
      """;
  private static final String HEADER = "Date,Unique Id,Tran Type,Cheque Number,Payee,Memo,Amount\n";
  private final BankStatementCsvParser parser =
      new BankStatementCsvParser(
          BankStatementCsvParser.DEFAULT_MAX_SOURCE_BYTES,
          BankStatementCsvParser.DEFAULT_MAX_TRANSACTION_ROWS);

  @Test
  public void parseShouldPreserveAccountIdentityAndOriginalTransactionFields() {
    // arrange
    var csv =
        PREAMBLE + HEADER + "2026/08/03,0000000001,Transfer,00123, Cards Ltd , memo ,+94.10\n";

    // act
    var statement = parser.parse(csv);

    // assert
    assertThat(statement.bankAccount()).isEqualTo("12-0001-0000123-00");
    assertThat(statement.transactions())
        .containsExactly(
            new BankStatementTransaction(
                8,
                LocalDate.of(2026, 8, 3),
                "0000000001",
                "Transfer",
                "00123",
                " Cards Ltd ",
                " memo ",
                new BigDecimal("94.10")));
  }

  @Test
  public void parseShouldRetainSourceOrderAndDuplicateRows() {
    // arrange
    var csv =
        PREAMBLE
            + HEADER
            + "2026/08/04,2026080401,Transfer,,Cards,Sale,10.00\n"
            + "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00\n"
            + "2026/08/04,2026080401,Transfer,,Cards,Sale,10.00\n";

    // act
    var statement = parser.parse(csv);

    // assert
    assertThat(statement.transactions())
        .extracting(BankStatementTransaction::bankTransactionId)
        .containsExactly("2026080401", "2026080302", "2026080401");
    assertThat(statement.transactions())
        .extracting(BankStatementTransaction::sourceRowNumber)
        .containsExactly(8, 9, 10);
  }

  @Test
  public void parseShouldKeepExplicitlyEmptyTextFields() {
    // arrange
    var csv = PREAMBLE + HEADER + "2026/08/03,2026080302,,,,,1000\n";

    // act
    var transaction = parser.parse(csv).transactions().getFirst();

    // assert
    assertThat(transaction.transactionType()).isEmpty();
    assertThat(transaction.chequeNumber()).isEmpty();
    assertThat(transaction.payee()).isEmpty();
    assertThat(transaction.memo()).isEmpty();
    assertThat(transaction.amount()).isEqualTo(new BigDecimal("1000.00"));
  }

  @Test
  public void parseShouldMapQuotedHeadersAfterBlankPreambleLines() {
    // arrange
    var csv =
        PREAMBLE.replace("Bank 12", "\nBank 12")
            + "\"Date\",\"Unique Id\",\"Tran Type\",\"Cheque"
            + " Number\",\"Payee\",\"Memo\",\"Amount\"\n"
            + "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00\n";

    // act
    var transaction = parser.parse(csv).transactions().getFirst();

    // assert
    assertThat(transaction.sourceRowNumber()).isEqualTo(9);
    assertThat(transaction.bankTransactionId()).isEqualTo("2026080302");
    assertThat(transaction.amount()).isEqualTo(new BigDecimal("1000.00"));
  }

  @Test
  public void parseShouldTrackPhysicalLinesThroughBomBlankLinesAndQuotedNewlines() {
    // arrange
    var csv =
        ("\ufeff"
                + PREAMBLE
                + HEADER
                + "\n"
                + "2026/08/03,2026080302,Transfer,,\"Cards, \"\"North\"\"\",\"line one\n"
                + "line two\",-0.10\n"
                + "\n"
                + "2026/08/04,2026080401,Transfer,,Cards,,94.00\n")
            .replace("\n", "\r\n");

    // act
    var transactions = parser.parse(csv).transactions();

    // assert
    assertThat(transactions).hasSize(2);
    assertThat(transactions.getFirst().sourceRowNumber()).isEqualTo(9);
    assertThat(transactions.getFirst().payee()).isEqualTo("Cards, \"North\"");
    assertThat(transactions.getFirst().memo()).isEqualTo("line one\r\nline two");
    assertThat(transactions.getFirst().amount()).isEqualTo(new BigDecimal("-0.10"));
    assertThat(transactions.getLast().sourceRowNumber()).isEqualTo(12);
  }

  @Test
  public void parseShouldAcceptThreeDigitAccountSuffixesWithoutChangingThem() {
    // arrange
    var csv =
        PREAMBLE.replace("0000123-00", "0000123-001")
            + HEADER
            + "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00\n";

    // act
    var statement = parser.parse(csv);

    // assert
    assertThat(statement.bankAccount()).isEqualTo("12-0001-0000123-001");
  }

  @Test
  public void parseShouldRejectEmptySources() {
    // arrange
    var sources = List.of("", "\n\r\n ", "\ufeff\n");

    // act / assert
    for (var csv : sources) {
      assertThatThrownBy(() -> parser.parse(csv))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("CSV is empty");
    }
  }

  @Test
  public void parseShouldRejectStatementsWithoutTransactions() {
    // arrange
    var csv = PREAMBLE + HEADER + "\n";

    // act / assert
    assertThatThrownBy(() -> parser.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("CSV contains no transactions");
  }

  @Test
  public void parseShouldRejectMissingOrUnsupportedHeaders() {
    // arrange
    var changedHeader = HEADER.replace("Payee,Memo", "Memo,Payee");

    // act / assert
    assertThatThrownBy(() -> parser.parse(PREAMBLE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("statement header is missing");
    assertThatThrownBy(() -> parser.parse(PREAMBLE + changedHeader))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 7: unsupported statement header");
  }

  @Test
  public void parseShouldRejectMissingMalformedOrRepeatedAccountMetadata() {
    // arrange
    var account = "Bank 12; Branch 0001; Account 0000123-00 (Everyday)\n";
    var missingAccount = PREAMBLE.replace(account, "") + HEADER;
    var malformedAccount = PREAMBLE.replace("Branch 0001", "Branch invalid") + HEADER;
    var repeatedAccount = PREAMBLE + account + HEADER;

    // act / assert
    assertThatThrownBy(() -> parser.parse(missingAccount))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 6: bank account metadata is missing");
    assertThatThrownBy(() -> parser.parse(malformedAccount))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: invalid bank account metadata");
    assertThatThrownBy(() -> parser.parse(repeatedAccount))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 7: bank account metadata is repeated");
  }

  @Test
  public void parseShouldRejectUnsupportedMetadataWithoutExposingItsContents() {
    // arrange
    var csv = "private account information\n" + PREAMBLE + HEADER;

    // act / assert
    assertThatThrownBy(() -> parser.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 1: unsupported statement metadata or header")
        .hasNoCause();
  }

  @Test
  public void parseShouldRejectMalformedCsvWithoutExposingItsContents() {
    // arrange
    var csv = PREAMBLE + HEADER + "2026/08/03,2026080302,Transfer,,\"private transaction\n";

    // act / assert
    assertThatThrownBy(() -> parser.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageMatching("row [0-9]+: invalid CSV")
        .hasNoCause();
  }

  @Test
  public void parseShouldRejectTransactionsWithWrongFieldCounts() {
    // arrange
    var rows =
        List.of(
            "2026/08/03,2026080302,Transfer,,Owner,1000.00\n",
            "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00,extra\n");

    // act / assert
    for (var row : rows) {
      assertThatThrownBy(() -> parser.parse(PREAMBLE + HEADER + row))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("row 8: invalid CSV")
          .hasNoCause();
    }
  }

  @Test
  public void parseShouldRejectInvalidDatesWithoutReturningEarlierValidRows() {
    // arrange
    var validRow = "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00\n";
    var invalidDates = List.of("2027/02/29", "2026/13/01", "2026/2/03", "2026-08-03", "");

    // act / assert
    for (var date : invalidDates) {
      var csv = PREAMBLE + HEADER + validRow + date + ",2026080301,Transfer,,Cards,,10.00\n";
      assertThatThrownBy(() -> parser.parse(csv))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("row 9: Date must be a valid yyyy/MM/dd date")
          .hasNoCause();
    }
  }

  @Test
  public void parseShouldAcceptValidLeapDaysAndUseTheExplicitDate() {
    // arrange
    var csv = PREAMBLE + HEADER + "2028/02/29,0000000001,Transfer,,Cards,,10.00\n";

    // act
    var transaction = parser.parse(csv).transactions().getFirst();

    // assert
    assertThat(transaction.date()).isEqualTo(LocalDate.of(2028, 2, 29));
    assertThat(transaction.bankTransactionId()).isEqualTo("0000000001");
  }

  @Test
  public void parseShouldRejectMissingOrUnsupportedTransactionIds() {
    // arrange
    var invalidIds = List.of("", "202608031", "20260803021", "202608030x", " 2026080302");

    // act / assert
    for (var id : invalidIds) {
      var csv = PREAMBLE + HEADER + "2026/08/03," + id + ",Transfer,,Owner,Float,1000.00\n";
      assertThatThrownBy(() -> parser.parse(csv))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("row 8: Unique Id must contain ten digits");
    }
  }

  @Test
  public void parseShouldRejectMissingOrUnsupportedAmounts() {
    // arrange
    var invalidAmounts = List.of("", "NaN", "1e2", " 10.00", "\"1,000.00\"");

    // act / assert
    for (var amount : invalidAmounts) {
      var csv = PREAMBLE + HEADER + "2026/08/03,2026080302,Transfer,,Owner,Float," + amount + "\n";
      assertThatThrownBy(() -> parser.parse(csv))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("row 8: Amount must be a decimal NZD amount");
    }
  }

  @Test
  public void parseShouldRejectFractionalCentsWithoutRounding() {
    // arrange
    var csv = PREAMBLE + HEADER + "2026/08/03,2026080302,Transfer,,Owner,Float,-1.001\n";

    // act / assert
    assertThatThrownBy(() -> parser.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 8: Amount must not contain fractional cents")
        .hasNoCause();
  }

  @Test
  public void parseShouldValidateAmountsInDuplicateAndPreCommencementRows() {
    // arrange
    var validRow = "2026/08/03,2026080302,Transfer,,Owner,Float,1000.00\n";
    var invalidRows =
        List.of(
            "2026/08/03,2026080302,Transfer,,Owner,Float,invalid\n",
            "2026/08/03,2026080301,Transfer,,Cards,,invalid\n");

    // act / assert
    for (var invalidRow : invalidRows) {
      assertThatThrownBy(() -> parser.parse(PREAMBLE + HEADER + validRow + invalidRow))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("row 9: Amount must be a decimal NZD amount");
    }
  }

  @Test
  public void parseShouldAcceptAmountsWithEquivalentDecimalRepresentations() {
    // arrange
    var csv =
        PREAMBLE
            + HEADER
            + "2026/08/03,2026080302,Transfer,,Owner,Float,1000.000\n"
            + "2026/08/04,2026080401,Transfer,,Cards,,94.1\n";

    // act
    var transactions = parser.parse(csv).transactions();

    // assert
    assertThat(transactions.getFirst().amount()).isEqualTo(new BigDecimal("1000.00"));
    assertThat(transactions.getLast().amount()).isEqualTo(new BigDecimal("94.10"));
  }

  @Test
  public void parseShouldApplyByteLimitsToUtf8IncludingTheBom() {
    // arrange
    var csv = "\ufeff" + PREAMBLE + HEADER + "2026/08/03,2026080302,Transfer,,Pokémon,,10.00\n";
    var byteCount = csv.getBytes(StandardCharsets.UTF_8).length;
    var exactLimit = new BankStatementCsvParser(byteCount, 1);
    var tooSmall = new BankStatementCsvParser(byteCount - 1, 1);

    // act / assert
    assertThat(exactLimit.parse(csv).transactions()).hasSize(1);
    assertThatThrownBy(() -> tooSmall.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("CSV exceeds the source byte limit");
  }

  @Test
  public void parseShouldCountDuplicateAndExcludedRowsTowardTheRowLimit() {
    // arrange
    var csv =
        PREAMBLE
            + HEADER
            + "2026/08/03,2026080301,Transfer,,Cards,,10.00\n"
            + "2026/08/03,2026080301,Transfer,,Cards,,10.00\n";
    var exactLimit = new BankStatementCsvParser(1024, 2);
    var tooSmall = new BankStatementCsvParser(1024, 1);

    // act / assert
    assertThat(exactLimit.parse(csv).transactions()).hasSize(2);
    assertThatThrownBy(() -> tooSmall.parse(csv))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 9: CSV exceeds the transaction row limit");
  }
}
