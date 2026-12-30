package com.jordansimsmith.footballcalendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.amazonaws.services.lambda.runtime.events.ScheduledEvent;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.notifications.FakeNotificationPublisher;
import com.jordansimsmith.time.FakeClock;
import java.time.Instant;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Testcontainers
@NullMarked
public class UpdateFixturesHandlerIntegrationTest {
  private static final int NRF_COMP_ID = 12869;

  private FakeClock fakeClock;
  private FakeNotificationPublisher fakeNotificationPublisher;
  private FakeNrfClient fakeNrfClient;
  private FakeFootballFixClient fakeFootballFixClient;
  private FakeSubfootballClient fakeSubfootballClient;
  private FakeTeamsFactory fakeTeamsFactory;
  private DynamoDbTable<FootballCalendarItem> footballCalendarTable;

  private UpdateFixturesHandler updateFixturesHandler;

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

    fakeClock = factory.fakeClock();
    fakeNotificationPublisher = factory.fakeNotificationPublisher();
    fakeNrfClient = factory.fakeNrfClient();
    fakeFootballFixClient = factory.fakeFootballFixClient();
    fakeSubfootballClient = factory.fakeSubfootballClient();
    fakeTeamsFactory = factory.fakeTeamsFactory();
    footballCalendarTable = factory.footballCalendarTable();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    updateFixturesHandler = new UpdateFixturesHandler(factory);
  }

  @Test
  void handleRequestShouldSaveNrfFixturesAndFilterByTeamName() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    var existingFixtureId = "123456";
    var existingFixture =
        FootballCalendarItem.create(
            "Flamingos",
            existingFixtureId,
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-07T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    footballCalendarTable.putItem(existingFixture);

    var leagueFixture =
        new NrfClient.NrfFixture(
            existingFixtureId,
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-08T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");

    var nonFlamingoFixture =
        new NrfClient.NrfFixture(
            "345678",
            "Ellerslie AFC Crimson",
            "Ellerslie AFC Wild Potros",
            Instant.parse("2026-05-15T16:00:00Z"),
            "Michaels Ave Reserve: Field 3",
            "Michaels Avenue Reserve",
            -36.8700,
            174.7300,
            "Confirmed");

    fakeNrfClient.addFixture(NRF_COMP_ID, leagueFixture);
    fakeNrfClient.addFixture(NRF_COMP_ID, nonFlamingoFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    assertThat(items).hasSize(1);
    assertThat(items).allMatch(item -> "Flamingos".equals(item.getTeam()));
    assertThat(items).allMatch(item -> item.getPk().equals("TEAM#Flamingos"));
    assertThat(items).noneMatch(item -> item.getMatchId().equals(nonFlamingoFixture.id()));

    var updatedItem =
        items.stream()
            .filter(item -> item.getMatchId().equals(existingFixtureId))
            .findFirst()
            .orElseThrow();
    assertThat(updatedItem.getHomeTeam()).isEqualTo(leagueFixture.homeTeamName());
    assertThat(updatedItem.getAwayTeam()).isEqualTo(leagueFixture.awayTeamName());
    assertThat(updatedItem.getTimestamp())
        .isEqualTo(leagueFixture.timestamp())
        .isNotEqualTo(existingFixture.getTimestamp());
    assertThat(updatedItem.getVenue()).isEqualTo(leagueFixture.venue());
    assertThat(updatedItem.getAddress()).isEqualTo(leagueFixture.address());
    assertThat(updatedItem.getLatitude()).isCloseTo(leagueFixture.latitude(), within(0.00001));
    assertThat(updatedItem.getLongitude()).isCloseTo(leagueFixture.longitude(), within(0.00001));
    assertThat(updatedItem.getStatus()).isEqualTo(leagueFixture.status());
    assertThat(updatedItem.getSk()).isEqualTo("MATCH#" + existingFixtureId);
  }

  @Test
  void handleRequestShouldDeleteFixturesThatNoLongerExistInApi() {
    // arrange
    var testTime = Instant.parse("2023-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    // Create three pre-existing fixtures in DB
    var existingFixture1 =
        FootballCalendarItem.create(
            "Flamingos",
            "fixture1",
            "Eastern Suburbs AFC",
            "Ellerslie AFC Flamingos M",
            Instant.parse("2023-05-07T14:00:00Z"),
            "Madills Farm",
            "20 Melanesia Road, Kohimarama, Auckland",
            -36.8485,
            174.8582,
            "Scheduled");

    var existingFixture2 =
        FootballCalendarItem.create(
            "Flamingos",
            "fixture2",
            "Ellerslie AFC Flamingos M",
            "Auckland United",
            Instant.parse("2023-05-14T14:00:00Z"),
            "Ellerslie Domain",
            "10 Main Highway, Ellerslie, Auckland",
            -36.8995,
            174.8140,
            "Scheduled");

    var existingFixture3 =
        FootballCalendarItem.create(
            "Flamingos",
            "fixture3",
            "Ellerslie AFC Flamingos M",
            "Western Springs",
            Instant.parse("2023-05-21T14:00:00Z"),
            "Seddon Fields",
            "180 Meola Road, Point Chevalier, Auckland",
            -36.8605,
            174.7280,
            "Scheduled");

    footballCalendarTable.putItem(existingFixture1);
    footballCalendarTable.putItem(existingFixture2);
    footballCalendarTable.putItem(existingFixture3);

    // Only add fixtures 1 and 2 to the API response (fixture3 is now canceled/removed)
    var apiFixture1 =
        new NrfClient.NrfFixture(
            "fixture1",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2023-05-07T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");

    var apiFixture2 =
        new NrfClient.NrfFixture(
            "fixture2",
            "Ellerslie AFC Flamingos",
            "Manukau City AFC Mayhem",
            Instant.parse("2023-05-14T14:00:00Z"),
            "Ellerslie Domain: Field 1",
            "Ellerslie Domain",
            -36.8995,
            174.8140,
            "Confirmed");

    fakeNrfClient.addFixture(NRF_COMP_ID, apiFixture1);
    fakeNrfClient.addFixture(NRF_COMP_ID, apiFixture2);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    // Should only have 2 items - the fixtures returned by the API
    assertThat(items).hasSize(2);

    // Verify the correct fixtures exist
    assertThat(items).anyMatch(item -> item.getMatchId().equals("fixture1"));
    assertThat(items).anyMatch(item -> item.getMatchId().equals("fixture2"));

    // Verify fixture3 was deleted
    assertThat(items).noneMatch(item -> item.getMatchId().equals("fixture3"));
  }

  @Test
  void handleRequestShouldSaveFootballFixFixturesToDb() {
    // arrange
    var testTime = Instant.parse("2025-10-23T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.FootballFixTeam(
            "Flamingos Sevens",
            "flamingoes",
            "13",
            "131",
            "89",
            "6030",
            "3/25 Normanby Road, Mount Eden, Auckland 1024"));

    // add Football Fix fixtures
    var flamingoesFixture =
        new FootballFixClient.FootballFixture(
            "148617", "Lad FC", "Flamingoes", Instant.parse("2025-10-23T08:40:00Z"), "Field 2");

    var nonFlamingoesFixture =
        new FootballFixClient.FootballFixture(
            "148618",
            "Jesus and the Shepherds",
            "G-Raves RC",
            Instant.parse("2025-10-23T07:20:00Z"),
            "Field 1");

    fakeFootballFixClient.addFixture("6030", flamingoesFixture);
    fakeFootballFixClient.addFixture("6030", nonFlamingoesFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    // should only have 1 item - the Flamingoes fixture
    assertThat(items).hasSize(1);

    // verify team
    assertThat(items).allMatch(item -> "Flamingos Sevens".equals(item.getTeam()));
    assertThat(items).allMatch(item -> item.getPk().equals("TEAM#Flamingos Sevens"));

    // verify non-flamingoes fixture is not saved
    assertThat(items).noneMatch(item -> item.getMatchId().equals(nonFlamingoesFixture.id()));

    // verify Flamingoes fixture
    var item = items.get(0);
    assertThat(item.getMatchId()).isEqualTo(flamingoesFixture.id());
    assertThat(item.getHomeTeam()).isEqualTo(flamingoesFixture.homeTeamName());
    assertThat(item.getAwayTeam()).isEqualTo(flamingoesFixture.awayTeamName());
    assertThat(item.getTimestamp()).isEqualTo(flamingoesFixture.timestamp());
    assertThat(item.getVenue()).isEqualTo(flamingoesFixture.venue());
    assertThat(item.getAddress()).isEqualTo("3/25 Normanby Road, Mount Eden, Auckland 1024");
    assertThat(item.getLatitude()).isNull();
    assertThat(item.getLongitude()).isNull();
    assertThat(item.getStatus()).isNull();
    assertThat(item.getSk()).isEqualTo("MATCH#148617");
  }

  @Test
  void handleRequestShouldSaveFixturesFromBothNrfAndFootballFix() {
    // arrange
    var testTime = Instant.parse("2025-10-23T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    // add NRF team
    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    // add Football Fix team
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
        new NrfClient.NrfFixture(
            "123456",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2025-10-25T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");

    fakeNrfClient.addFixture(NRF_COMP_ID, nrfFixture);

    // add Football Fix fixture
    var footballFixFixture =
        new FootballFixClient.FootballFixture(
            "148617", "Flamingoes", "Lad FC", Instant.parse("2025-10-30T07:20:00Z"), "Field 2");

    fakeFootballFixClient.addFixture("6030", footballFixFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    // should have 2 items - one from each source
    assertThat(items).hasSize(2);

    // verify NRF fixture
    var nrfItem =
        items.stream()
            .filter(item -> item.getMatchId().equals(nrfFixture.id()))
            .findFirst()
            .orElseThrow();
    assertThat(nrfItem.getTeam()).isEqualTo("Flamingos");
    assertThat(nrfItem.getHomeTeam()).isEqualTo(nrfFixture.homeTeamName());
    assertThat(nrfItem.getAwayTeam()).isEqualTo(nrfFixture.awayTeamName());
    assertThat(nrfItem.getTimestamp()).isEqualTo(nrfFixture.timestamp());
    assertThat(nrfItem.getVenue()).isEqualTo(nrfFixture.venue());
    assertThat(nrfItem.getLatitude()).isCloseTo(nrfFixture.latitude(), within(0.00001));
    assertThat(nrfItem.getLongitude()).isCloseTo(nrfFixture.longitude(), within(0.00001));
    assertThat(nrfItem.getStatus()).isEqualTo(nrfFixture.status());

    // verify Football Fix fixture
    var footballFixItem =
        items.stream()
            .filter(item -> item.getMatchId().equals(footballFixFixture.id()))
            .findFirst()
            .orElseThrow();
    assertThat(footballFixItem.getTeam()).isEqualTo("Flamingos Sevens");
    assertThat(footballFixItem.getHomeTeam()).isEqualTo(footballFixFixture.homeTeamName());
    assertThat(footballFixItem.getAwayTeam()).isEqualTo(footballFixFixture.awayTeamName());
    assertThat(footballFixItem.getTimestamp()).isEqualTo(footballFixFixture.timestamp());
    assertThat(footballFixItem.getVenue()).isEqualTo(footballFixFixture.venue());
    assertThat(footballFixItem.getLatitude()).isNull();
    assertThat(footballFixItem.getLongitude()).isNull();
    assertThat(footballFixItem.getStatus()).isNull();
  }

  @Test
  void handleRequestShouldSaveSubfootballFixturesToDb() {
    // arrange
    var testTime = Instant.parse("2025-10-28T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.SubfootballTeam(
            "Man I Love Football", "4326", "Park Road, Parnell, Auckland 1010"));

    var manILoveFootballFixture =
        new SubfootballClient.SubfootballFixture(
            "8c19b36f-0b5d-41f9-aa9c-2779b6fff277",
            "Man I Love Football",
            "Swede as Bro FC",
            Instant.parse("2025-10-28T04:50:00Z"),
            "Field Black",
            "Auckland Domain, Auckland");

    var otherTeamFixture =
        new SubfootballClient.SubfootballFixture(
            "different-uid",
            "Other Team A",
            "Other Team B",
            Instant.parse("2025-10-28T05:00:00Z"),
            "Field White",
            "Another Venue");

    fakeSubfootballClient.addFixture("4326", manILoveFootballFixture);
    fakeSubfootballClient.addFixture("4326", otherTeamFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    // should have 2 items - all fixtures from this team's calendar
    assertThat(items).hasSize(2);

    // verify all items have team="Man I Love Football"
    assertThat(items).allMatch(item -> "Man I Love Football".equals(item.getTeam()));
    assertThat(items).allMatch(item -> item.getPk().equals("TEAM#Man I Love Football"));

    // verify Man I Love Football fixture
    var item =
        items.stream()
            .filter(i -> i.getMatchId().equals(manILoveFootballFixture.id()))
            .findFirst()
            .orElseThrow();
    assertThat(item.getHomeTeam()).isEqualTo(manILoveFootballFixture.homeTeamName());
    assertThat(item.getAwayTeam()).isEqualTo(manILoveFootballFixture.awayTeamName());
    assertThat(item.getTimestamp()).isEqualTo(manILoveFootballFixture.timestamp());
    assertThat(item.getVenue()).isEqualTo(manILoveFootballFixture.venue());
    assertThat(item.getAddress()).isEqualTo("Park Road, Parnell, Auckland 1010");
    assertThat(item.getLatitude()).isNull();
    assertThat(item.getLongitude()).isNull();
    assertThat(item.getStatus()).isNull();
    assertThat(item.getSk()).isEqualTo("MATCH#" + manILoveFootballFixture.id());
  }

  @Test
  void handleRequestShouldSaveFixturesFromAllThreeSources() {
    // arrange
    var testTime = Instant.parse("2025-10-28T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    // add NRF team
    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    // add Football Fix team
    fakeTeamsFactory.addTeam(
        new TeamsFactory.FootballFixTeam(
            "Flamingos Sevens",
            "flamingoes",
            "13",
            "131",
            "89",
            "6030",
            "3/25 Normanby Road, Mount Eden, Auckland 1024"));

    // add Subfootball team
    fakeTeamsFactory.addTeam(
        new TeamsFactory.SubfootballTeam(
            "Man I Love Football", "4326", "Park Road, Parnell, Auckland 1010"));

    // add NRF fixture
    var nrfFixture =
        new NrfClient.NrfFixture(
            "nrf-123",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2025-10-25T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");

    fakeNrfClient.addFixture(NRF_COMP_ID, nrfFixture);

    // add Football Fix fixture
    var footballFixFixture =
        new FootballFixClient.FootballFixture(
            "ff-456", "Flamingoes", "Lad FC", Instant.parse("2025-10-30T07:20:00Z"), "Field 2");

    fakeFootballFixClient.addFixture("6030", footballFixFixture);

    // add Subfootball fixture
    var subfootballFixture =
        new SubfootballClient.SubfootballFixture(
            "sub-789",
            "Man I Love Football",
            "Swede as Bro FC",
            Instant.parse("2025-10-28T04:50:00Z"),
            "Field Black",
            "Auckland Domain, Auckland");

    fakeSubfootballClient.addFixture("4326", subfootballFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var items = footballCalendarTable.scan().items().stream().toList();

    // should have 3 items - one from each source
    assertThat(items).hasSize(3);

    // verify NRF fixture
    var nrfItem =
        items.stream().filter(item -> item.getMatchId().equals(nrfFixture.id())).findFirst();
    assertThat(nrfItem).isPresent();
    assertThat(nrfItem.get().getTeam()).isEqualTo("Flamingos");
    assertThat(nrfItem.get().getHomeTeam()).isEqualTo(nrfFixture.homeTeamName());

    // verify Football Fix fixture
    var footballFixItem =
        items.stream()
            .filter(item -> item.getMatchId().equals(footballFixFixture.id()))
            .findFirst();
    assertThat(footballFixItem).isPresent();
    assertThat(footballFixItem.get().getTeam()).isEqualTo("Flamingos Sevens");
    assertThat(footballFixItem.get().getHomeTeam()).isEqualTo(footballFixFixture.homeTeamName());

    // verify Subfootball fixture
    var subfootballItem =
        items.stream()
            .filter(item -> item.getMatchId().equals(subfootballFixture.id()))
            .findFirst();
    assertThat(subfootballItem).isPresent();
    assertThat(subfootballItem.get().getTeam()).isEqualTo("Man I Love Football");
    assertThat(subfootballItem.get().getHomeTeam()).isEqualTo(subfootballFixture.homeTeamName());
  }

  @Test
  void handleRequestShouldSendNotificationWhenUpcomingFixtureModified() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    var existingFixture =
        FootballCalendarItem.create(
            "Flamingos",
            "123456",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-04T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    footballCalendarTable.putItem(existingFixture);

    var updatedFixture =
        new NrfClient.NrfFixture(
            "123456",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-05T14:00:00Z"),
            "Ellerslie Domain: Field 1",
            "Ellerslie Domain",
            -36.8995,
            174.8140,
            "Confirmed");
    fakeNrfClient.addFixture(NRF_COMP_ID, updatedFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var notifications = fakeNotificationPublisher.findNotifications(UpdateFixturesHandler.TOPIC);
    assertThat(notifications).hasSize(1);

    var notification = notifications.get(0);
    assertThat(notification.subject()).isEqualTo("Football calendar fixture updated");
    assertThat(notification.message()).contains("MODIFIED");
    assertThat(notification.message()).contains("Flamingos");
    assertThat(notification.message()).contains("2026-05-04T14:00:00Z");
    assertThat(notification.message()).contains("2026-05-05T14:00:00Z");
    assertThat(notification.message()).contains("Madills Farm: Field 3");
    assertThat(notification.message()).contains("Ellerslie Domain: Field 1");
  }

  @Test
  void handleRequestShouldSendNotificationWhenUpcomingFixtureAdded() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    var newFixture =
        new NrfClient.NrfFixture(
            "new-123",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-05T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    fakeNrfClient.addFixture(NRF_COMP_ID, newFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var notifications = fakeNotificationPublisher.findNotifications(UpdateFixturesHandler.TOPIC);
    assertThat(notifications).hasSize(1);

    var notification = notifications.get(0);
    assertThat(notification.subject()).isEqualTo("Football calendar fixture updated");
    assertThat(notification.message()).contains("ADDED");
    assertThat(notification.message()).contains("Flamingos");
    assertThat(notification.message()).contains("2026-05-05T14:00:00Z");
  }

  @Test
  void handleRequestShouldSendNotificationWhenUpcomingFixtureRemoved() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    var existingFixture =
        FootballCalendarItem.create(
            "Flamingos",
            "to-remove",
            "Ellerslie AFC Flamingos",
            "Western Springs",
            Instant.parse("2026-05-04T14:00:00Z"),
            "Seddon Fields",
            "180 Meola Road, Point Chevalier, Auckland",
            -36.8605,
            174.7280,
            "Scheduled");
    footballCalendarTable.putItem(existingFixture);

    // return a different fixture so the existing one gets removed
    var keptFixture =
        new NrfClient.NrfFixture(
            "kept-123",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-06T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    fakeNrfClient.addFixture(NRF_COMP_ID, keptFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var notifications = fakeNotificationPublisher.findNotifications(UpdateFixturesHandler.TOPIC);
    assertThat(notifications).hasSize(1);

    var notification = notifications.get(0);
    assertThat(notification.subject()).isEqualTo("Football calendar fixture updated");
    assertThat(notification.message()).contains("REMOVED");
    assertThat(notification.message()).contains("Flamingos");
    assertThat(notification.message()).contains("Seddon Fields");
    assertThat(notification.message()).contains("ADDED");
  }

  @Test
  void handleRequestShouldNotSendNotificationWhenFixtureBeyondSevenDaysChanges() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    // existing fixture is more than 7 days away
    var existingFixture =
        FootballCalendarItem.create(
            "Flamingos",
            "far-away",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-20T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    footballCalendarTable.putItem(existingFixture);

    // updated fixture has different venue but still beyond 7 days
    var updatedFixture =
        new NrfClient.NrfFixture(
            "far-away",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-20T14:00:00Z"),
            "Ellerslie Domain: Field 1",
            "Ellerslie Domain",
            -36.8995,
            174.8140,
            "Confirmed");
    fakeNrfClient.addFixture(NRF_COMP_ID, updatedFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var notifications = fakeNotificationPublisher.findNotifications(UpdateFixturesHandler.TOPIC);
    assertThat(notifications).isEmpty();
  }

  @Test
  void handleRequestShouldNotSendNotificationWhenNoUpcomingFixturesChange() {
    // arrange
    var testTime = Instant.parse("2026-05-01T10:00:00Z");
    fakeClock.setTime(testTime);
    var event = new ScheduledEvent();

    fakeTeamsFactory.addTeam(
        new TeamsFactory.NorthernRegionalFootballTeam(
            "Flamingos", "flamingo", NRF_COMP_ID, 9701, 721150, 2026));

    // existing fixture within 7 days with identical data
    var existingFixture =
        FootballCalendarItem.create(
            "Flamingos",
            "unchanged",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-04T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    footballCalendarTable.putItem(existingFixture);

    // API returns identical data
    var sameFixture =
        new NrfClient.NrfFixture(
            "unchanged",
            "Eastern Suburbs AFC Tekkerslavakia",
            "Ellerslie AFC Flamingos",
            Instant.parse("2026-05-04T14:00:00Z"),
            "Madills Farm: Field 3",
            "Madills Farm Recreation Reserve",
            -36.8485,
            174.8582,
            "Confirmed");
    fakeNrfClient.addFixture(NRF_COMP_ID, sameFixture);

    // act
    updateFixturesHandler.handleRequest(event, null);

    // assert
    var notifications = fakeNotificationPublisher.findNotifications(UpdateFixturesHandler.TOPIC);
    assertThat(notifications).isEmpty();
  }
}
