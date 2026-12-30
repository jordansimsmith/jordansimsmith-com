package com.jordansimsmith.eventcalendar;

import static org.assertj.core.api.Assertions.assertThat;

import biweekly.Biweekly;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@Testcontainers
@NullMarked
public class GetCalendarSubscriptionHandlerIntegrationTest {
  private static final String STADIUM_URL =
      "https://www.aucklandstadiums.co.nz/our-venues/go-media-stadium";

  private DynamoDbClient dynamoDbClient;
  private DynamoDbTable<EventCalendarItem> eventCalendarTable;
  private GetCalendarSubscriptionHandler getCalendarSubscriptionHandler;

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  @BeforeAll
  static void setUpBeforeClass() {
    var factory = EventCalendarTestFactory.create(dynamoDbContainer.getEndpoint());
    var table = factory.eventCalendarTable();
    DynamoDbUtils.createTable(factory.dynamoDbClient(), table);
  }

  @BeforeEach
  void setUp() {
    var factory = EventCalendarTestFactory.create(dynamoDbContainer.getEndpoint());

    dynamoDbClient = factory.dynamoDbClient();
    eventCalendarTable = factory.eventCalendarTable();

    DynamoDbUtils.reset(dynamoDbClient);

    getCalendarSubscriptionHandler = new GetCalendarSubscriptionHandler(factory);
  }

  @Test
  void handleRequestShouldReturnStadiumEventsWhenMeetupEventsExist() {
    // arrange
    var warriors =
        EventCalendarItem.createStadiumEvent(
            STADIUM_URL,
            "Warriors vs Storm",
            "https://www.aucklandstadiums.co.nz/event/warriors-storm",
            "Box office opens at 5:30PM, Gates open at 6:30PM",
            LocalDateTime.of(2024, 3, 25, 19, 30).toInstant(ZoneOffset.UTC));
    var concert =
        EventCalendarItem.createStadiumEvent(
            STADIUM_URL,
            "Taylor Swift Concert",
            "https://www.aucklandstadiums.co.nz/event/taylor-swift",
            "Box office opens at 6PM, Gates open at 7PM",
            LocalDateTime.of(2024, 4, 15, 20, 0).toInstant(ZoneOffset.UTC));
    var cricket =
        EventCalendarItem.createStadiumEvent(
            STADIUM_URL,
            "Black Caps vs Australia",
            "https://www.aucklandstadiums.co.nz/event/black-caps-australia",
            "Box office opens at 12PM, Gates open at 1PM",
            LocalDateTime.of(2024, 5, 1, 14, 0).toInstant(ZoneOffset.UTC));

    eventCalendarTable.putItem(warriors);
    eventCalendarTable.putItem(concert);
    eventCalendarTable.putItem(cricket);

    var meetupGroupUrl = "https://www.meetup.com/auckland-japanese-english-exchange-enkai-縁会";
    var meetupEventUrl = meetupGroupUrl + "/events/123";
    dynamoDbClient.putItem(
        request ->
            request
                .tableName(eventCalendarTable.tableName())
                .item(
                    Map.of(
                        "pk", AttributeValue.fromS("MEETUP_GROUP#" + meetupGroupUrl),
                        "sk", AttributeValue.fromS("EVENT#" + meetupEventUrl),
                        "title", AttributeValue.fromS("Japanese English Exchange"),
                        "event_url", AttributeValue.fromS(meetupEventUrl),
                        "timestamp", AttributeValue.fromN("1711094400"),
                        "meetup_group_url", AttributeValue.fromS(meetupGroupUrl),
                        "location", AttributeValue.fromS("The Occidental, Auckland"))));

    var event = new APIGatewayV2HTTPEvent();

    // act
    var response = getCalendarSubscriptionHandler.handleRequest(event, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(response.getHeaders()).containsEntry("Content-Type", "text/calendar; charset=utf-8");

    var calendar = Biweekly.parse(response.getBody()).first();
    assertThat(calendar).isNotNull();
    assertThat(calendar.getProductId().getValue())
        .isEqualTo("-//jordansimsmith.com//Event Calendar//EN");

    var events = calendar.getEvents();
    assertThat(events).hasSize(3);

    // verify events are present (order doesn't matter)
    assertThat(events)
        .anySatisfy(
            event1 -> {
              assertThat(event1.getSummary().getValue()).isEqualTo("Warriors vs Storm");
              assertThat(event1.getDateStart().getValue())
                  .isEqualTo(Date.from(warriors.getTimestamp()));
              assertThat(event1.getDescription().getValue())
                  .isEqualTo("Box office opens at 5:30PM, Gates open at 6:30PM");
              assertThat(event1.getUrl().getValue())
                  .isEqualTo("https://www.aucklandstadiums.co.nz/event/warriors-storm");
            });

    assertThat(events)
        .anySatisfy(
            event1 -> {
              assertThat(event1.getSummary().getValue()).isEqualTo("Taylor Swift Concert");
              assertThat(event1.getDateStart().getValue())
                  .isEqualTo(Date.from(concert.getTimestamp()));
              assertThat(event1.getDescription().getValue())
                  .isEqualTo("Box office opens at 6PM, Gates open at 7PM");
              assertThat(event1.getUrl().getValue())
                  .isEqualTo("https://www.aucklandstadiums.co.nz/event/taylor-swift");
            });

    assertThat(events)
        .anySatisfy(
            event1 -> {
              assertThat(event1.getSummary().getValue()).isEqualTo("Black Caps vs Australia");
              assertThat(event1.getDateStart().getValue())
                  .isEqualTo(Date.from(cricket.getTimestamp()));
              assertThat(event1.getDescription().getValue())
                  .isEqualTo("Box office opens at 12PM, Gates open at 1PM");
              assertThat(event1.getUrl().getValue())
                  .isEqualTo("https://www.aucklandstadiums.co.nz/event/black-caps-australia");
            });
  }
}
