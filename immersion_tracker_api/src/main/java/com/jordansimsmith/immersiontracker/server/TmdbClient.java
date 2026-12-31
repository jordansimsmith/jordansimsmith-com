package com.jordansimsmith.immersiontracker.server;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface TmdbClient {
  record Movie(int id, String name, @Nullable String image, Duration duration) {}

  Movie getMovie(int id);
}
