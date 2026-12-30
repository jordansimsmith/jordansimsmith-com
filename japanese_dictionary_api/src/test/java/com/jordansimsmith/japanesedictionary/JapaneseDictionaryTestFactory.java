package com.jordansimsmith.japanesedictionary;

import com.jordansimsmith.dynamodb.DynamoDbTestModule;
import com.jordansimsmith.http.RequestContextModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.time.ClockTestModule;
import com.jordansimsmith.time.FakeClock;
import dagger.BindsInstance;
import dagger.Component;
import java.net.URI;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;

@Singleton
@Component(
    modules = {
      ObjectMapperModule.class,
      ClockTestModule.class,
      DynamoDbTestModule.class,
      RequestContextModule.class,
      JapaneseDictionaryModule.class
    })
@NullMarked
public interface JapaneseDictionaryTestFactory extends JapaneseDictionaryFactory {
  FakeClock fakeClock();

  @Component.Factory
  interface Factory {
    JapaneseDictionaryTestFactory create(
        @BindsInstance @Named("dynamoDbEndpoint") URI dynamoDbEndpoint);
  }

  static JapaneseDictionaryTestFactory create(URI dynamoDbEndpoint) {
    return DaggerJapaneseDictionaryTestFactory.factory().create(dynamoDbEndpoint);
  }
}
