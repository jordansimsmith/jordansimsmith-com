package com.jordansimsmith.eventcalendar;

import com.jordansimsmith.dynamodb.DynamoDbModule;
import dagger.Component;
import javax.inject.Singleton;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Singleton
@Component(modules = {DynamoDbModule.class, EventCalendarModule.class})
public interface EventCalendarFactory {
  DynamoDbTable<EventCalendarItem> eventCalendarTable();

  GoMediaEventClient goMediaEventClient();

  static EventCalendarFactory create() {
    return DaggerEventCalendarFactory.create();
  }
}
