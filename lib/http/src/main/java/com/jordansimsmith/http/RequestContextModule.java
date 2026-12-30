package com.jordansimsmith.http;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;

@Module
@NullMarked
public class RequestContextModule {
  @Provides
  @Singleton
  RequestContextFactory requestContextFactory() {
    return new RequestContextFactory();
  }
}
