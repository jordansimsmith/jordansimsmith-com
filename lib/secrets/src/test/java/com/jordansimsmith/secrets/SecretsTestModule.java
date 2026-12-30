package com.jordansimsmith.secrets;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;

@Module
@NullMarked
public class SecretsTestModule {

  @Provides
  @Singleton
  FakeSecrets fakeSecrets() {
    return new FakeSecrets();
  }

  @Provides
  @Singleton
  Secrets secrets(FakeSecrets fakeSecrets) {
    return fakeSecrets;
  }
}
