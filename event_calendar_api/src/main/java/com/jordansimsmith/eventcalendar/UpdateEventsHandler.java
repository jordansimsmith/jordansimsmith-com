package com.jordansimsmith.eventcalendar;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.ScheduledEvent;
import com.google.common.annotations.VisibleForTesting;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

@NullMarked
public class UpdateEventsHandler implements RequestHandler<ScheduledEvent, Void> {
  private static final Logger logger = LoggerFactory.getLogger(UpdateEventsHandler.class);

  private final DynamoDbTable<EventCalendarItem> eventCalendarTable;
  private final GoMediaEventClient goMediaEventClient;

  public UpdateEventsHandler() {
    this(EventCalendarFactory.create());
  }

  @VisibleForTesting
  UpdateEventsHandler(EventCalendarFactory factory) {
    this.eventCalendarTable = factory.eventCalendarTable();
    this.goMediaEventClient = factory.goMediaEventClient();
  }

  @Override
  public @Nullable Void handleRequest(ScheduledEvent event, @Nullable Context context) {
    try {
      return doHandleRequest();
    } catch (Exception e) {
      logger.error("Error processing event calendar update", e);
      throw new RuntimeException(e);
    }
  }

  private @Nullable Void doHandleRequest() {
    var eventsByPk =
        findGoMediaEvents().stream().collect(Collectors.groupingBy(EventCalendarItem::getPk));

    // process each PK separately
    for (var entry : eventsByPk.entrySet()) {
      var pk = entry.getKey();
      var events = entry.getValue();

      // fetch all existing events for this PK from DynamoDB
      var existingEvents =
          eventCalendarTable
              .query(QueryConditional.keyEqualTo(Key.builder().partitionValue(pk).build()))
              .items()
              .stream()
              .toList();

      // create a set of event sort keys from the API response to use for comparison
      var currentEventSortKeys =
          events.stream().map(EventCalendarItem::getSk).collect(Collectors.toSet());

      // delete events that no longer exist in the API response
      for (var existingEvent : existingEvents) {
        if (!currentEventSortKeys.contains(existingEvent.getSk())) {
          eventCalendarTable.deleteItem(existingEvent);
        }
      }

      // save/update each event to dynamodb
      for (var item : events) {
        eventCalendarTable.putItem(item);
      }
    }

    return null;
  }

  private List<EventCalendarItem> findGoMediaEvents() {
    var events = goMediaEventClient.findEvents();

    return events.stream()
        .map(
            goMediaEvent ->
                EventCalendarItem.createStadiumEvent(
                    goMediaEvent.stadiumUrl(),
                    goMediaEvent.title(),
                    goMediaEvent.eventUrl(),
                    goMediaEvent.eventInfo(),
                    goMediaEvent.startTime()))
        .toList();
  }
}
