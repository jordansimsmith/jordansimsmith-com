package com.jordansimsmith.time;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;

@Module
@NullMarked
public class ClockModule {
  @Provides
  @Singleton
  Clock clock() {
    return new SystemClock();
  }
}
