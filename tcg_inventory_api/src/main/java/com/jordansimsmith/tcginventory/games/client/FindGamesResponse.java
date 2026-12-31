package com.jordansimsmith.tcginventory.games.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record FindGamesResponse(@JsonProperty("games") List<Game> games) {}
