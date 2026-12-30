package com.jordansimsmith.japanesedictionary;

import com.jordansimsmith.localstack.LocalStackContainer;
import java.net.URI;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class JapaneseDictionaryContainer extends LocalStackContainer<JapaneseDictionaryContainer> {
  public JapaneseDictionaryContainer() {
    super("test.properties", "japanesedictionary.image.name", "japanesedictionary.image.loader");
  }

  @SuppressWarnings("HttpUrlsUsage")
  public URI getApiUrl() {
    return URI.create(
        "http://%s:%d/restapis/japanese_dictionary/local/_user_request_"
            .formatted(this.getHost(), this.getLocalstackPort()));
  }
}
