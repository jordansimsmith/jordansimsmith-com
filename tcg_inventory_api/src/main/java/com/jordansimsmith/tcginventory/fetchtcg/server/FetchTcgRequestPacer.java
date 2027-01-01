package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.google.common.annotations.VisibleForTesting;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FetchTcgRequestPacer implements Runnable {
  private static final long MINIMUM_INTERVAL_NANOS = TimeUnit.MILLISECONDS.toNanos(500);
  private static final long MAXIMUM_INTERVAL_NANOS = TimeUnit.MILLISECONDS.toNanos(1000);

  private final LongSupplier nanoTime;
  private final LongSupplier intervalNanos;
  private final LongConsumer sleepNanos;
  private long previousRequestStartedAtNanos;
  private boolean hasPreviousRequestStarted;

  public FetchTcgRequestPacer() {
    this(
        System::nanoTime,
        () -> ThreadLocalRandom.current().nextLong(MINIMUM_INTERVAL_NANOS, MAXIMUM_INTERVAL_NANOS),
        FetchTcgRequestPacer::sleepNanos);
  }

  @VisibleForTesting
  FetchTcgRequestPacer(LongSupplier nanoTime, LongSupplier intervalNanos, LongConsumer sleepNanos) {
    this.nanoTime = nanoTime;
    this.intervalNanos = intervalNanos;
    this.sleepNanos = sleepNanos;
  }

  @Override
  public synchronized void run() {
    var now = nanoTime.getAsLong();
    var elapsedNanos = hasPreviousRequestStarted ? now - previousRequestStartedAtNanos : 0;
    var waitNanos = Math.max(0, intervalNanos.getAsLong() - elapsedNanos);
    if (waitNanos > 0) {
      sleepNanos.accept(waitNanos);
    }
    previousRequestStartedAtNanos = nanoTime.getAsLong();
    hasPreviousRequestStarted = true;
  }

  private static void sleepNanos(long nanos) {
    try {
      TimeUnit.NANOSECONDS.sleep(nanos);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
