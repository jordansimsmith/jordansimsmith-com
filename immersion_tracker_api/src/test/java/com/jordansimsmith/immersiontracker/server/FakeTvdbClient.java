package com.jordansimsmith.immersiontracker.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FakeTvdbClient implements TvdbClient {
  private final Map<Integer, Show> shows = new HashMap<>();

  @Override
  public Show getShow(int id) {
    return Objects.requireNonNull(shows.get(id));
  }

  public void addShow(Show show) {
    shows.put(show.id(), show);
  }

  public void reset() {
    shows.clear();
  }
}
