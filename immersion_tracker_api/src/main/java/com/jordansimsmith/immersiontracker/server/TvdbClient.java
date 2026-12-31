package com.jordansimsmith.immersiontracker.server;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TvdbClient {
  record Show(int id, String name, String image, Duration averageRuntime) {}

  Show getShow(int id);
}
