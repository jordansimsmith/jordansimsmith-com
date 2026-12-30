package com.jordansimsmith.prompts;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;

@Module
@NullMarked
public class PromptsModule {

  @Provides
  @Singleton
  PromptRegistry promptRegistry() {
    return new ClasspathPromptRegistry();
  }
}
