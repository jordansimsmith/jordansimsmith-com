package com.jordansimsmith.tcginventory.fetchtcg.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class FetchTcgRequestPacerTest {
  @Test
  void runShouldSubtractResponseTimeFromSleep() {
    // arrange
    var now = new AtomicLong();
    var sleptNanos = new ArrayList<Long>();
    var pacer =
        new FetchTcgRequestPacer(
            now::get,
            () -> 800_000_000L,
            nanos -> {
              sleptNanos.add(nanos);
              now.addAndGet(nanos);
            });

    // act
    pacer.run();
    now.addAndGet(300_000_000L);
    pacer.run();

    // assert
    assertThat(sleptNanos).containsExactly(800_000_000L, 500_000_000L);
  }

  @Test
  void runShouldNotSleepWhenResponseExceedsRequestInterval() {
    // arrange
    var now = new AtomicLong();
    var sleptNanos = new ArrayList<Long>();
    var pacer =
        new FetchTcgRequestPacer(
            now::get,
            () -> 800_000_000L,
            nanos -> {
              sleptNanos.add(nanos);
              now.addAndGet(nanos);
            });

    // act
    pacer.run();
    now.addAndGet(900_000_000L);
    pacer.run();

    // assert
    assertThat(sleptNanos).containsExactly(800_000_000L);
  }
}
