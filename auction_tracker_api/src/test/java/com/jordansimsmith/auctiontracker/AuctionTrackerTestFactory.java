package com.jordansimsmith.auctiontracker;

import com.jordansimsmith.dynamodb.DynamoDbTestModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.llm.FakeLlmClient;
import com.jordansimsmith.notifications.FakeNotificationPublisher;
import com.jordansimsmith.notifications.NotificationTestModule;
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
      ClockTestModule.class,
      DynamoDbTestModule.class,
      ObjectMapperModule.class,
      NotificationTestModule.class,
      AuctionTrackerTestModule.class,
    })
@NullMarked
public interface AuctionTrackerTestFactory extends AuctionTrackerFactory {
  FakeClock fakeClock();

  DynamoDbClient dynamoDbClient();

  FakeNotificationPublisher fakeNotificationPublisher();

  FakeExcludedSellerUsernameFactory fakeExcludedSellerUsernameFactory();

  FakeSearchFactory fakeSearchFactory();

  FakeTradeMeClient fakeTradeMeClient();

  FakeLlmClient fakeLlmClient();

  @Component.Factory
  interface Factory {
    AuctionTrackerTestFactory create(
        @BindsInstance @Named("dynamoDbEndpoint") URI dynamoDbEndpoint);
  }

  static AuctionTrackerTestFactory create(URI dynamoDbEndpoint) {
    return DaggerAuctionTrackerTestFactory.factory().create(dynamoDbEndpoint);
  }
}
