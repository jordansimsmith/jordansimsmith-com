package com.jordansimsmith.booktracker;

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
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Singleton
@Component(
    modules = {
      ObjectMapperModule.class,
      ClockTestModule.class,
      DynamoDbTestModule.class,
      RequestContextModule.class,
      BookTrackerTestModule.class
    })
@NullMarked
public interface BookTrackerTestFactory extends BookTrackerFactory {
  FakeClock fakeClock();

  DynamoDbClient dynamoDbClient();

  @Component.Factory
  interface Factory {
    BookTrackerTestFactory create(@BindsInstance @Named("dynamoDbEndpoint") URI dynamoDbEndpoint);
  }

  static BookTrackerTestFactory create(URI dynamoDbEndpoint) {
    return DaggerBookTrackerTestFactory.factory().create(dynamoDbEndpoint);
  }
}
