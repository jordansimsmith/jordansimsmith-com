package com.jordansimsmith.tcginventory.sifts.server;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import com.jordansimsmith.tcginventory.games.client.Game;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

public class ManaBoxCsvParser implements SiftCsvParser {
  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ManaBoxRow(
      @JsonProperty("Name") String name,
      @JsonProperty("Set code") String setCode,
      @JsonProperty("Set name") String setName,
      @JsonProperty("Collector number") String collectorNumber,
      @JsonProperty("Foil") String finish,
      @JsonProperty("Scryfall ID") String externalId,
      @JsonProperty("Purchase price") String purchasePrice,
      @JsonProperty("Purchase price currency") String purchasePriceCurrency) {}

  private record ParsedManaBoxRow(
      String name,
      String setCode,
      String setName,
      String collectorNumber,
      String finish,
      String externalId,
      @Nullable String purchasePrice) {}

  @Override
  public List<ParsedSiftRow> parse(String csv, Game game) {
    var content = csv.startsWith("\ufeff") ? csv.substring(1) : csv;
    if (content.isBlank()) {
      throw new IllegalArgumentException("CSV is empty");
    }

    var mapper = new CsvMapper();
    var schema = CsvSchema.emptySchema().withHeader();
    List<ManaBoxRow> rawRows;
    try {
      rawRows =
          mapper.readerFor(ManaBoxRow.class).with(schema).<ManaBoxRow>readValues(content).readAll();
    } catch (IOException e) {
      throw new IllegalArgumentException("invalid CSV: " + e.getMessage(), e);
    }
    if (rawRows.isEmpty()) {
      throw new IllegalArgumentException("CSV contains no cards");
    }

    var parsedRows = new ArrayList<ParsedManaBoxRow>();
    for (int index = 0; index < rawRows.size(); index++) {
      var rowNumber = index + 2;
      var row = rawRows.get(index);
      parsedRows.add(parseRow(row, rowNumber, game));
    }

    Collections.reverse(parsedRows);
    var positionedRows = new ArrayList<ParsedSiftRow>(parsedRows.size());
    for (int index = 0; index < parsedRows.size(); index++) {
      var row = parsedRows.get(index);
      positionedRows.add(
          new ParsedSiftRow(
              index + 1,
              row.name(),
              row.setCode(),
              row.setName(),
              row.collectorNumber(),
              row.finish(),
              row.externalId(),
              row.purchasePrice()));
    }
    return List.copyOf(positionedRows);
  }

  private static ParsedManaBoxRow parseRow(ManaBoxRow row, int rowNumber, Game game) {
    requireNonBlank(row.name(), "Name", rowNumber);
    requireNonBlank(row.setCode(), "Set code", rowNumber);
    requireNonBlank(row.setName(), "Set name", rowNumber);
    requireNonBlank(row.collectorNumber(), "Collector number", rowNumber);
    requireNonBlank(row.externalId(), "Scryfall ID", rowNumber);
    if (!"USD".equals(row.purchasePriceCurrency())) {
      throw new IllegalArgumentException(
          "row "
              + rowNumber
              + ": Purchase price currency must be USD, found "
              + row.purchasePriceCurrency());
    }

    var finish = row.finish() == null ? "" : row.finish().toLowerCase(Locale.ROOT);
    if (game.finishes().stream().noneMatch(candidate -> candidate.id().equals(finish))) {
      throw new IllegalArgumentException("row " + rowNumber + ": Foil must be a supported finish");
    }

    return new ParsedManaBoxRow(
        row.name(),
        row.setCode().toLowerCase(Locale.ROOT),
        row.setName(),
        row.collectorNumber(),
        finish,
        row.externalId(),
        parsePrice(row.purchasePrice(), rowNumber));
  }

  private static String parsePrice(String price, int rowNumber) {
    if (price == null || price.isBlank()) {
      return null;
    }
    try {
      return new BigDecimal(price).toPlainString();
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(
          "row " + rowNumber + ": Purchase price must be a decimal number", e);
    }
  }

  private static void requireNonBlank(String value, String column, int rowNumber) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("row " + rowNumber + ": " + column + " must not be empty");
    }
  }
}
