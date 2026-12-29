package com.jordansimsmith.tcginventory.sifts.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.tcginventory.games.client.Finish;
import com.jordansimsmith.tcginventory.games.client.Game;
import com.jordansimsmith.tcginventory.games.client.Language;
import java.util.List;
import org.junit.jupiter.api.Test;

class ManaBoxCsvParserTest {
  private static final String HEADER =
      "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Purchase price,Purchase"
          + " price currency";
  private static final Game GAME =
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
          List.of(
              new Finish("normal", "Normal"),
              new Finish("foil", "Foil"),
              new Finish("etched", "Etched")),
          List.of(),
          List.of(),
          List.of());

  private final ManaBoxCsvParser parser = new ManaBoxCsvParser();

  @Test
  void parseShouldReverseCsvRowsAndIgnoreManaBoxQuantities() {
    // arrange
    var csv =
        "\ufeff"
            + HEADER
            + "\nOpt,DOM,Dominaria,60,Normal,2,opaque/id,0.250,USD"
            + "\n\"Sol Ring, signed\",CMR,Commander Legends,472,Foil,1,another/id,0,USD";

    // act
    var rows = parser.parse(csv, GAME);

    // assert
    assertThat(rows)
        .containsExactly(
            new ParsedSiftRow(
                1,
                "Sol Ring, signed",
                "cmr",
                "Commander Legends",
                "472",
                "foil",
                "another/id",
                "0"),
            new ParsedSiftRow(2, "Opt", "dom", "Dominaria", "60", "normal", "opaque/id", "0.250"));
  }

  @Test
  void parseShouldPreserveOccurrencesAndMissingPricesWhenRowsAreDuplicated() {
    // arrange
    var csv =
        HEADER
            + "\nOpt,DOM,Dominaria,60,Normal,1,opaque/id,,USD"
            + "\nOpt,DOM,Dominaria,60,Normal,1,opaque/id,0.25,USD";

    // act
    var rows = parser.parse(csv, GAME);

    // assert
    assertThat(rows).hasSize(2);
    assertThat(rows).extracting(ParsedSiftRow::position).containsExactly(1, 2);
    assertThat(rows).extracting(ParsedSiftRow::purchasePrice).containsExactly("0.25", null);
  }

  @Test
  void parseShouldIgnoreAdditionalColumnsWhenReadingManaBoxRows() {
    // arrange
    var csv =
        "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Purchase price,Purchase"
            + " price currency,Condition,Language,Rarity\n"
            + "Opt,DOM,Dominaria,60,Normal,1,opaque/id,0.25,USD,poor,ja,common";

    // act
    var rows = parser.parse(csv, GAME);

    // assert
    assertThat(rows).hasSize(1);
  }

  @Test
  void parseShouldRejectMissingFieldsAndInvalidFinishesWhenReadingRows() {
    // arrange / act / assert
    assertThatThrownBy(
            () -> parser.parse(HEADER + "\n,DOM,Dominaria,60,Normal,1,opaque/id,0.25,USD", GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: Name must not be empty");
    assertThatThrownBy(
            () ->
                parser.parse(HEADER + "\nOpt,DOM,Dominaria,60,unknown,1,opaque/id,0.25,USD", GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: Foil must be a supported finish");
  }

  @Test
  void parseShouldRejectMissingAndNonUsdCurrenciesWhenReadingRows() {
    // arrange
    var noCurrency = HEADER + "\nOpt,DOM,Dominaria,60,Normal,1,id,0.25,";
    var nzdCurrency = HEADER + "\nOpt,DOM,Dominaria,60,Normal,1,id,0.25,NZD";

    // act / assert
    assertThatThrownBy(() -> parser.parse(noCurrency, GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: Purchase price currency must be USD, found ");
    assertThatThrownBy(() -> parser.parse(nzdCurrency, GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: Purchase price currency must be USD, found NZD");
  }

  @Test
  void parseShouldRejectInvalidPricesWhenReadingRows() {
    // arrange
    var badPrice = HEADER + "\nOpt,DOM,Dominaria,60,Normal,1,id,free,USD";

    // act / assert
    assertThatThrownBy(() -> parser.parse(badPrice, GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("row 2: Purchase price must be a decimal number");
  }

  @Test
  void parseShouldRejectEmptyAndHeaderOnlyInputWhenNoCardsExist() {
    // arrange / act / assert
    assertThatThrownBy(() -> parser.parse("", GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("CSV is empty");
    assertThatThrownBy(() -> parser.parse(HEADER, GAME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("CSV contains no cards");
  }
}
