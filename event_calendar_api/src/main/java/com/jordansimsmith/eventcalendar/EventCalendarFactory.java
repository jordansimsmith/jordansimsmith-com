package com.jordansimsmith.eventcalendar;

import com.jordansimsmith.dynamodb.DynamoDbModule;
import dagger.Component;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Singleton
@Component(modules = {DynamoDbModule.class, EventCalendarModule.class})
@NullMarked
public interface EventCalendarFactory {
  DynamoDbTable<EventCalendarItem> eventCalendarTable();

  GoMediaEventClient goMediaEventClient();

  static EventCalendarFactory create() {
    return DaggerEventCalendarFactory.create();
  }
}
