package com.jordansimsmith.packinglist;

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
      PackingListTestModule.class
    })
@NullMarked
public interface PackingListTestFactory extends PackingListFactory {
  FakeClock fakeClock();

  FakeTemplatesFactory fakeTemplatesFactory();

  DynamoDbClient dynamoDbClient();

  @Component.Factory
  interface Factory {
    PackingListTestFactory create(@BindsInstance @Named("dynamoDbEndpoint") URI dynamoDbEndpoint);
  }

  static PackingListTestFactory create(URI dynamoDbEndpoint) {
    return DaggerPackingListTestFactory.factory().create(dynamoDbEndpoint);
  }
}
