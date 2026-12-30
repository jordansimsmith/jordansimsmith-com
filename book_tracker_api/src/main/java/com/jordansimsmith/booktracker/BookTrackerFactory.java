package com.jordansimsmith.booktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbModule;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.http.RequestContextModule;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.time.ClockModule;
import dagger.Component;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Singleton
@Component(
    modules = {
      ObjectMapperModule.class,
      ClockModule.class,
      DynamoDbModule.class,
      RequestContextModule.class,
      BookTrackerModule.class
    })
@NullMarked
public interface BookTrackerFactory {
  ObjectMapper objectMapper();

  Clock clock();

  RequestContextFactory requestContextFactory();

  HttpResponseFactory httpResponseFactory();

  DynamoDbTable<BookTrackerItem> bookTrackerTable();

  BookValidator bookValidator();

  static BookTrackerFactory create() {
    return DaggerBookTrackerFactory.create();
  }
}
