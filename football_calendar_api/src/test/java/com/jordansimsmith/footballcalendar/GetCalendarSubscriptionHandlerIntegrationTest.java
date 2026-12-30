package com.jordansimsmith.footballcalendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import biweekly.Biweekly;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import java.time.Instant;
import java.util.Date;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Testcontainers
@NullMarked
public class GetCalendarSubscriptionHandlerIntegrationTest {

  private FakeTeamsFactory fakeTeamsFactory;
  private DynamoDbTable<FootballCalendarItem> footballCalendarTable;
  private GetCalendarSubscriptionHandler getCalendarSubscriptionHandler;

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  @BeforeAll
  static void setUpBeforeClass() {
    var factory = FootballCalendarTestFactory.create(dynamoDbContainer.getEndpoint());
    var table = factory.footballCalendarTable();
    DynamoDbUtils.createTable(factory.dynamoDbClient(), table);
  }

  @BeforeEach
  void setUp() {
    var factory = FootballCalendarTestFactory.create(dynamoDbContainer.getEndpoint());

    fakeTeamsFactory = factory.fakeTeamsFactory();
    footballCalendarTable = factory.footballCalendarTable();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    getCalendarSubscriptionHandler = new GetCalendarSubscriptionHandler(factory);
  }

  @Test
  void shouldReturnEmptyCalendarWhenNoFixtures() {
    // arrange
    var event = APIGatewayV2HTTPEvent.builder().build();

    // act
    var response = getCalendarSubscriptionHandler.handleRequest(event, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(response.getHeaders().get("Content-Type")).isEqualTo("text/calendar; charset=utf-8");

    var calendar = Biweekly.parse(response.getBody()).first();
    assertThat(calendar).isNotNull();
    assertThat(calendar.getProductId().getValue())
        .isEqualTo("-//jordansimsmith.com//Football Calendar//EN");
    assertThat(calendar.getEvents()).isEmpty();
  }

  @Test
  void shouldReturnFixturesInCalendar() {
    // arrange
    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", 12869, 9701, 721150, 2026));

    var fixture =
        FootballCalendarItem.create(
            "Flamingos",
            "6334635",
            "Bucklands Beach AFC Dusties",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-04-18T01:00:00Z"),
            "Lloyd Elsmore Pk: Field 2",
            "Lloyd Elsmore Park",
            -36.910553,
            174.90271,
            "Confirmed");
    footballCalendarTable.putItem(fixture);

    var event = APIGatewayV2HTTPEvent.builder().build();

    // act
    var response = getCalendarSubscriptionHandler.handleRequest(event, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);

    var calendar = Biweekly.parse(response.getBody()).first();
    assertThat(calendar).isNotNull();
    assertThat(calendar.getEvents()).hasSize(1);

    var calendarEvent = calendar.getEvents().get(0);
    assertThat(calendarEvent.getSummary().getValue())
        .isEqualTo("Bucklands Beach AFC Dusties vs Ellerslie AFC Flamingos");
    assertThat(calendarEvent.getDateStart().getValue())
        .isEqualTo(Date.from(Instant.parse("2026-04-18T01:00:00Z")));
    assertThat(calendarEvent.getLocation().getValue())
        .isEqualTo("Lloyd Elsmore Pk: Field 2, Lloyd Elsmore Park");
    assertThat(calendarEvent.getDescription().getValue()).contains("Confirmed");
    assertThat(calendarEvent.getGeo().getLatitude()).isCloseTo(-36.910553, within(0.00001));
    assertThat(calendarEvent.getGeo().getLongitude()).isCloseTo(174.90271, within(0.00001));
  }

  @Test
  void shouldReturnFootballFixFixturesInCalendar() {
    // arrange
    fakeTeamsFactory.addTeam(
        new TeamsFactory.FootballFixTeam(
            "Flamingos Sevens",
            "flamingoes",
            "13",
            "131",
            "89",
            "6030",
            "3/25 Normanby Road, Mount Eden, Auckland 1024"));

    var fixture =
        FootballCalendarItem.create(
            "Flamingos Sevens",
            "148617",
            "Lad FC",
            "Flamingoes",
            Instant.parse("2025-10-23T08:40:00Z"),
            "Field 2",
            "3/25 Normanby Road, Mount Eden, Auckland 1024",
            null,
            null,
            null);
    footballCalendarTable.putItem(fixture);

    var event = APIGatewayV2HTTPEvent.builder().build();

    // act
    var response = getCalendarSubscriptionHandler.handleRequest(event, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);

    var calendar = Biweekly.parse(response.getBody()).first();
    assertThat(calendar).isNotNull();
    assertThat(calendar.getEvents()).hasSize(1);

    var calendarEvent = calendar.getEvents().get(0);
    assertThat(calendarEvent.getSummary().getValue()).isEqualTo("Lad FC vs Flamingoes");
    assertThat(calendarEvent.getDateStart().getValue())
        .isEqualTo(Date.from(Instant.parse("2025-10-23T08:40:00Z")));
    assertThat(calendarEvent.getLocation().getValue())
        .isEqualTo("Field 2, 3/25 Normanby Road, Mount Eden, Auckland 1024");
    assertThat(calendarEvent.getGeo()).isNull();
  }

  @Test
  void shouldReturnBothNrfAndFootballFixFixturesInCalendar() {
    // arrange
    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", 12869, 9701, 721150, 2026));
    fakeTeamsFactory.addTeam(
        new TeamsFactory.FootballFixTeam(
            "Flamingos Sevens",
            "flamingoes",
            "13",
            "131",
            "89",
            "6030",
            "3/25 Normanby Road, Mount Eden, Auckland 1024"));

    // add NRF fixture
    var nrfFixture =
        FootballCalendarItem.create(
            "Flamingos",
            "6334635",
            "Bucklands Beach AFC Dusties",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-04-18T01:00:00Z"),
            "Lloyd Elsmore Pk: Field 2",
            "Lloyd Elsmore Park",
            -36.910553,
            174.90271,
            "Confirmed");
    footballCalendarTable.putItem(nrfFixture);

    // add Football Fix fixture
    var footballFixFixture =
        FootballCalendarItem.create(
            "Flamingos Sevens",
            "148617",
            "Flamingoes",
            "Lad FC",
            Instant.parse("2025-10-30T07:20:00Z"),
            "Field 2",
            "3/25 Normanby Road, Mount Eden, Auckland 1024",
            null,
            null,
            null);
    footballCalendarTable.putItem(footballFixFixture);

    var event = APIGatewayV2HTTPEvent.builder().build();

    // act
    var response = getCalendarSubscriptionHandler.handleRequest(event, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);

    var calendar = Biweekly.parse(response.getBody()).first();
    assertThat(calendar).isNotNull();
    assertThat(calendar.getEvents()).hasSize(2);

    // verify events are present
    var summaries = calendar.getEvents().stream().map(e -> e.getSummary().getValue()).toList();
    assertThat(summaries)
        .containsExactlyInAnyOrder(
            "Bucklands Beach AFC Dusties vs Ellerslie AFC Flamingos", "Flamingoes vs Lad FC");
  }
}
