package com.jordansimsmith.time;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SystemClock implements Clock {
  @Override
  public Instant now() {
    return Instant.now();
  }
}
