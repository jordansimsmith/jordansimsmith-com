package com.jordansimsmith.eventcalendar;

import dagger.Module;
import dagger.Provides;
import java.net.URI;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class EventCalendarModule {
  @Provides
  @Singleton
  DynamoDbTable<EventCalendarItem> eventCalendarTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(EventCalendarItem.class);
    return dynamoDbEnhancedClient.table("event_calendar", schema);
  }

  @Provides
  @Singleton
  GoMediaEventClient goMediaEventClient() {
    var baseUrl = System.getenv("EVENT_CALENDAR_GOMEDIA_BASE_URL");
    if (baseUrl == null || baseUrl.isBlank()) {
      baseUrl = "https://www.aucklandstadiums.co.nz";
    }
    return new JsoupGoMediaEventClient(URI.create(baseUrl));
  }
}
