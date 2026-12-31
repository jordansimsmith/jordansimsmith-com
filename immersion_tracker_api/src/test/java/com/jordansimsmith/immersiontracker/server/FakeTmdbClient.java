package com.jordansimsmith.immersiontracker.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FakeTmdbClient implements TmdbClient {
  private final Map<Integer, Movie> movies = new HashMap<>();

  @Override
  public Movie getMovie(int id) {
    return Objects.requireNonNull(movies.get(id));
  }

  public void addMovie(Movie movie) {
    movies.put(movie.id(), movie);
  }

  public void reset() {
    movies.clear();
  }
}
