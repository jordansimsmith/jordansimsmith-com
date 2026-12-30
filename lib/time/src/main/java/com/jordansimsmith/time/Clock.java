package com.jordansimsmith.time;

import java.time.Instant;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Clock {
  Instant now();
}
