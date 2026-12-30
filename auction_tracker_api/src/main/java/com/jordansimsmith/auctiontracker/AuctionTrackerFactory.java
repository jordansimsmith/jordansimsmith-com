package com.jordansimsmith.auctiontracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.notifications.NotificationModule;
import com.jordansimsmith.notifications.NotificationPublisher;
import com.jordansimsmith.prompts.PromptsModule;
import com.jordansimsmith.secrets.SecretsModule;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.time.ClockModule;
import dagger.Component;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Singleton
@Component(
    modules = {
      ClockModule.class,
      DynamoDbModule.class,
      NotificationModule.class,
      ObjectMapperModule.class,
      PromptsModule.class,
      SecretsModule.class,
      AuctionTrackerModule.class
    })
@NullMarked
public interface AuctionTrackerFactory {
  ObjectMapper objectMapper();

  Clock clock();

  DynamoDbTable<AuctionTrackerItem> auctionTrackerTable();

  NotificationPublisher notificationPublisher();

  ExcludedSellerUsernameFactory excludedSellerUsernameFactory();

  SearchFactory searchFactory();

  TradeMeClient tradeMeClient();

  ListingFingerprinter listingFingerprinter();

  ListingJudge listingJudge();

  static AuctionTrackerFactory create() {
    return DaggerAuctionTrackerFactory.create();
  }
}
