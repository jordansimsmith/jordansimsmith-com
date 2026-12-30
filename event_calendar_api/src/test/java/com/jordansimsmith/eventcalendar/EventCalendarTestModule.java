package com.jordansimsmith.eventcalendar;

import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class EventCalendarTestModule {
  @Provides
  @Singleton
  DynamoDbTable<EventCalendarItem> eventCalendarTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(EventCalendarItem.class);
    return dynamoDbEnhancedClient.table("event_calendar", schema);
  }

  @Provides
  @Singleton
  FakeGoMediaEventClient fakeGoMediaEventClient() {
    return new FakeGoMediaEventClient();
  }

  @Provides
  @Singleton
  GoMediaEventClient goMediaEventClient(FakeGoMediaEventClient fakeGoMediaEventClient) {
    return fakeGoMediaEventClient;
  }
}
