package com.jordansimsmith.eventcalendar;

import com.jordansimsmith.dynamodb.DynamoDbTestModule;
import dagger.BindsInstance;
import dagger.Component;
import java.net.URI;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Singleton
@Component(modules = {DynamoDbTestModule.class, EventCalendarTestModule.class})
@NullMarked
public interface EventCalendarTestFactory extends EventCalendarFactory {
  DynamoDbClient dynamoDbClient();

  FakeGoMediaEventClient fakeGoMediaEventClient();

  @Component.Factory
  interface Factory {
    EventCalendarTestFactory create(@BindsInstance @Named("dynamoDbEndpoint") URI dynamoDbEndpoint);
  }

  static EventCalendarTestFactory create(URI dynamoDbEndpoint) {
    return DaggerEventCalendarTestFactory.factory().create(dynamoDbEndpoint);
  }
}
