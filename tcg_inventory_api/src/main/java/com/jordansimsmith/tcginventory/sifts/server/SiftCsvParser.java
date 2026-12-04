package com.jordansimsmith.tcginventory.sifts.server;

import com.jordansimsmith.tcginventory.games.client.Game;
import java.util.List;

public interface SiftCsvParser {
  List<ParsedSiftRow> parse(String csv, Game game);
}
