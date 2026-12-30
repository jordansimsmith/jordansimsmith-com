package com.jordansimsmith.eventcalendar;

import biweekly.Biweekly;
import biweekly.ICalendar;
import biweekly.component.VEvent;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import java.util.Date;
import java.util.HashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

@NullMarked
public class GetCalendarSubscriptionHandler
    implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

  private static final Logger LOGGER =
      LoggerFactory.getLogger(GetCalendarSubscriptionHandler.class);

  private final DynamoDbTable<EventCalendarItem> eventCalendarTable;

  public GetCalendarSubscriptionHandler() {
    this(EventCalendarFactory.create());
  }

  @VisibleForTesting
  GetCalendarSubscriptionHandler(EventCalendarFactory factory) {
    this.eventCalendarTable = factory.eventCalendarTable();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayV2HTTPEvent event, @Nullable Context context) {
    try {
      return doHandleRequest();
    } catch (Exception e) {
      LOGGER.error("Error processing calendar subscription request", e);
      throw new RuntimeException(e);
    }
  }

  private APIGatewayV2HTTPResponse doHandleRequest() {
    // create calendar
    var calendar = new ICalendar();
    calendar.setProductId("-//jordansimsmith.com//Event Calendar//EN");

    var stadiumPk = EventCalendarItem.formatStadiumEventPk(GoMediaEventClient.STADIUM_URL);
    var stadiumKey = Key.builder().partitionValue(stadiumPk).build();
    var items = eventCalendarTable.query(QueryConditional.keyEqualTo(stadiumKey)).items();

    // create ical events
    for (var item : items) {
      var vevent = new VEvent();
      vevent.setSummary(item.getTitle());
      vevent.setDateStart(Date.from(item.getTimestamp()));
      vevent.setDescription(item.getEventInfo());
      if (!Strings.isNullOrEmpty(item.getEventUrl())) {
        vevent.setUrl(item.getEventUrl());
      }
      calendar.addEvent(vevent);
    }

    // generate ical string
    var iCalString = Biweekly.write(calendar).go();

    // create response
    var headers = new HashMap<String, String>();
    headers.put("Content-Type", "text/calendar; charset=utf-8");

    return APIGatewayV2HTTPResponse.builder()
        .withStatusCode(200)
        .withHeaders(headers)
        .withBody(iCalString)
        .build();
  }
}
