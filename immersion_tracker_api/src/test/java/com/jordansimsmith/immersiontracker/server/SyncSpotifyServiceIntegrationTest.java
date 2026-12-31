package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncSpotifyRequest;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

@Testcontainers
@NullMarked
public class SyncSpotifyServiceIntegrationTest {
  private FakeClock clock;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private FakeSpotifyClient fakeSpotifyClient;

  private ImmersionTrackerService service;

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  @BeforeAll
  static void setUpBeforeClass() {
    var factory = ImmersionTrackerTestFactory.create(dynamoDbContainer.getEndpoint());
    var table = factory.immersionTrackerTable();
    DynamoDbUtils.createTable(factory.dynamoDbClient(), table);
  }

  @BeforeEach
  void setUp() {
    var factory = ImmersionTrackerTestFactory.create(dynamoDbContainer.getEndpoint());

    clock = factory.fakeClock();
    immersionTrackerTable = factory.immersionTrackerTable();
    fakeSpotifyClient = factory.fakeSpotifyClient();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void syncSpotifyShouldSyncSpotifyEpisodes() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "4qjerzMw8jfD30VOG0tjpK",
        "No 1 紹介(しょうかい) Introduction",
        "6Nl8RDfPxsk4h4bfWe76Kg",
        "The Miku Real Japanese Podcast",
        "https://i.scdn.co/image/miku-podcast-cover",
        Duration.ofMinutes(6).plusSeconds(28),
        LocalDate.of(2021, 3, 28));
    fakeSpotifyClient.setEpisodeDetails(
        "anotherEpisodeId",
        "Test Episode",
        "testShowId",
        "Test Show",
        "https://i.scdn.co/image/test-show-cover",
        Duration.ofMinutes(30).plusSeconds(15),
        LocalDate.of(2022, 1, 1));

    var body = new SyncSpotifyRequest(List.of("4qjerzMw8jfD30VOG0tjpK", "anotherEpisodeId"), false);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert

    assertThat(episodesAdded.episodesAdded()).isEqualTo(2);

    var items = queryUserItems(user);
    assertThat(items).hasSize(4);

    var episode1 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "6Nl8RDfPxsk4h4bfWe76Kg",
            "4qjerzMw8jfD30VOG0tjpK",
            "No 1 紹介(しょうかい) Introduction",
            Duration.ofMinutes(6).plusSeconds(28),
            clock.now());
    assertThat(items).contains(episode1);

    var episode2 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "testShowId",
            "anotherEpisodeId",
            "Test Episode",
            Duration.ofMinutes(30).plusSeconds(15),
            clock.now());
    assertThat(items).contains(episode2);

    var show1 =
        ImmersionTrackerItem.createSpotifyShow(
            user,
            "6Nl8RDfPxsk4h4bfWe76Kg",
            "The Miku Real Japanese Podcast",
            "https://i.scdn.co/image/miku-podcast-cover");
    assertThat(items).contains(show1);

    var show2 =
        ImmersionTrackerItem.createSpotifyShow(
            user, "testShowId", "Test Show", "https://i.scdn.co/image/test-show-cover");
    assertThat(items).contains(show2);
  }

  @Test
  void syncSpotifyShouldSkipDuplicateEpisodes() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "4qjerzMw8jfD30VOG0tjpK",
        "No 1 紹介(しょうかい) Introduction",
        "6Nl8RDfPxsk4h4bfWe76Kg",
        "The Miku Real Japanese Podcast",
        "https://i.scdn.co/image/miku-podcast-cover",
        Duration.ofMinutes(6).plusSeconds(28),
        LocalDate.of(2021, 3, 28));

    var existingEpisode =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "6Nl8RDfPxsk4h4bfWe76Kg",
            "4qjerzMw8jfD30VOG0tjpK",
            "Existing Title",
            Duration.ofMinutes(6).plusSeconds(30),
            Instant.EPOCH);
    immersionTrackerTable.putItem(existingEpisode);

    var body = new SyncSpotifyRequest(List.of("4qjerzMw8jfD30VOG0tjpK"), false);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert

    assertThat(episodesAdded.episodesAdded()).isEqualTo(0);

    var items = queryUserItems(user);
    assertThat(items).hasSize(1);
    assertThat(items.get(0)).isEqualTo(existingEpisode);
  }

  @Test
  void syncSpotifyShouldNotDuplicateShows() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "episode1",
        "Episode 1",
        "testShowId",
        "Test Show",
        "https://i.scdn.co/image/test-show-cover",
        Duration.ofMinutes(30).plusSeconds(15),
        LocalDate.of(2021, 3, 28));
    fakeSpotifyClient.setEpisodeDetails(
        "episode2",
        "Episode 2",
        "testShowId",
        "Test Show",
        "https://i.scdn.co/image/test-show-cover",
        Duration.ofMinutes(25).plusSeconds(20),
        LocalDate.of(2021, 4, 4));

    var body = new SyncSpotifyRequest(List.of("episode1", "episode2"), false);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert

    assertThat(episodesAdded.episodesAdded()).isEqualTo(2);

    var items = queryUserItems(user);
    assertThat(items).hasSize(3);

    var episode1 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "testShowId",
            "episode1",
            "Episode 1",
            Duration.ofMinutes(30).plusSeconds(15),
            clock.now());
    assertThat(items).contains(episode1);

    var episode2 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "testShowId",
            "episode2",
            "Episode 2",
            Duration.ofMinutes(25).plusSeconds(20),
            clock.now());
    assertThat(items).contains(episode2);

    var show =
        ImmersionTrackerItem.createSpotifyShow(
            user, "testShowId", "Test Show", "https://i.scdn.co/image/test-show-cover");
    assertThat(items).contains(show);
  }

  @Test
  void syncSpotifyShouldBackfillEpisodesOnOrBeforeTargetReleaseDate() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "targetEpisodeId",
        "Episode 3",
        "showId",
        "Show Name",
        "https://i.scdn.co/image/show-cover",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 4, 4));
    fakeSpotifyClient.setShowEpisodes(
        "showId",
        List.of(
            new SpotifyClient.Episode(
                "futureEpisodeId", "Episode 4", Duration.ofMinutes(11), LocalDate.of(2021, 4, 11)),
            new SpotifyClient.Episode(
                "targetEpisodeId", "Episode 3", Duration.ofMinutes(10), LocalDate.of(2021, 4, 4)),
            new SpotifyClient.Episode(
                "siblingEpisode2", "Episode 2", Duration.ofMinutes(9), LocalDate.of(2021, 3, 28)),
            new SpotifyClient.Episode(
                "siblingEpisode1", "Episode 1", Duration.ofMinutes(8), LocalDate.of(2021, 3, 21))));

    var body = new SyncSpotifyRequest(List.of("targetEpisodeId"), true);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert

    assertThat(episodesAdded.episodesAdded()).isEqualTo(3);

    var items = queryUserItems(user);
    assertThat(items).hasSize(4);

    var target =
        ImmersionTrackerItem.createSpotifyEpisode(
            user, "showId", "targetEpisodeId", "Episode 3", Duration.ofMinutes(10), clock.now());
    var sibling2 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user, "showId", "siblingEpisode2", "Episode 2", Duration.ofMinutes(9), clock.now());
    var sibling1 =
        ImmersionTrackerItem.createSpotifyEpisode(
            user, "showId", "siblingEpisode1", "Episode 1", Duration.ofMinutes(8), clock.now());
    var show =
        ImmersionTrackerItem.createSpotifyShow(
            user, "showId", "Show Name", "https://i.scdn.co/image/show-cover");

    assertThat(items).contains(target, sibling1, sibling2, show);
    assertThat(items.stream().flatMap(item -> Stream.ofNullable(item.getSpotifyEpisodeId())))
        .doesNotContain("futureEpisodeId");
  }

  @Test
  void syncSpotifyShouldSkipBackfilledSiblingsAlreadyPresent() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "targetEpisodeId",
        "Episode 2",
        "showId",
        "Show Name",
        "https://i.scdn.co/image/show-cover",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 3, 28));
    fakeSpotifyClient.setShowEpisodes(
        "showId",
        List.of(
            new SpotifyClient.Episode(
                "targetEpisodeId", "Episode 2", Duration.ofMinutes(10), LocalDate.of(2021, 3, 28)),
            new SpotifyClient.Episode(
                "existingSibling", "Episode 1", Duration.ofMinutes(9), LocalDate.of(2021, 3, 21))));

    var existingSibling =
        ImmersionTrackerItem.createSpotifyEpisode(
            user,
            "showId",
            "existingSibling",
            "Episode 1 (older)",
            Duration.ofMinutes(8),
            Instant.EPOCH);
    immersionTrackerTable.putItem(existingSibling);

    var body = new SyncSpotifyRequest(List.of("targetEpisodeId"), true);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert
    assertThat(episodesAdded.episodesAdded()).isEqualTo(1);

    var items = queryUserItems(user);
    assertThat(items).hasSize(3);

    var target =
        ImmersionTrackerItem.createSpotifyEpisode(
            user, "showId", "targetEpisodeId", "Episode 2", Duration.ofMinutes(10), clock.now());
    var show =
        ImmersionTrackerItem.createSpotifyShow(
            user, "showId", "Show Name", "https://i.scdn.co/image/show-cover");

    assertThat(items).contains(target, show, existingSibling);
  }

  @Test
  void syncSpotifyShouldBackfillAcrossMultipleTargets() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "showAEp2",
        "A2",
        "showA",
        "Show A",
        "https://i.scdn.co/image/show-a-cover",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 1, 8));
    fakeSpotifyClient.setEpisodeDetails(
        "showBEp1",
        "B1",
        "showB",
        "Show B",
        "https://i.scdn.co/image/show-b-cover",
        Duration.ofMinutes(15),
        LocalDate.of(2022, 5, 1));
    fakeSpotifyClient.setShowEpisodes(
        "showA",
        List.of(
            new SpotifyClient.Episode(
                "showAEp2", "A2", Duration.ofMinutes(10), LocalDate.of(2021, 1, 8)),
            new SpotifyClient.Episode(
                "showAEp1", "A1", Duration.ofMinutes(9), LocalDate.of(2021, 1, 1))));
    fakeSpotifyClient.setShowEpisodes(
        "showB",
        List.of(
            new SpotifyClient.Episode(
                "showBEp1", "B1", Duration.ofMinutes(15), LocalDate.of(2022, 5, 1))));

    var body = new SyncSpotifyRequest(List.of("showAEp2", "showBEp1"), true);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert
    assertThat(episodesAdded.episodesAdded()).isEqualTo(3);

    var items = queryUserItems(user);
    assertThat(items).hasSize(5);
    assertThat(items.stream().flatMap(item -> Stream.ofNullable(item.getSpotifyShowId())))
        .contains("showA", "showB");
  }

  @Test
  void syncSpotifyShouldHandleMixedReleaseDatePrecisionWhenBackfilling() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "targetEpisodeId",
        "Latest",
        "showId",
        "Show Name",
        "https://i.scdn.co/image/show-cover",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 6, 1));
    fakeSpotifyClient.setShowEpisodes(
        "showId",
        List.of(
            new SpotifyClient.Episode(
                "targetEpisodeId", "Latest", Duration.ofMinutes(10), LocalDate.of(2021, 6, 1)),
            new SpotifyClient.Episode(
                "monthEpisode", "Month", Duration.ofMinutes(9), LocalDate.of(2020, 6, 1)),
            new SpotifyClient.Episode(
                "yearEpisode", "Year", Duration.ofMinutes(8), LocalDate.of(2019, 1, 1))));

    var body = new SyncSpotifyRequest(List.of("targetEpisodeId"), true);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert
    assertThat(episodesAdded.episodesAdded()).isEqualTo(3);

    var items = queryUserItems(user);
    assertThat(items.stream().flatMap(item -> Stream.ofNullable(item.getSpotifyEpisodeId())))
        .contains("targetEpisodeId", "monthEpisode", "yearEpisode");
  }

  @Test
  void syncSpotifyShouldNotBackfillWhenFlagIsFalseOrAbsent() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeSpotifyClient.setEpisodeDetails(
        "targetEpisodeId",
        "Episode 2",
        "showId",
        "Show Name",
        "https://i.scdn.co/image/show-cover",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 3, 28));
    fakeSpotifyClient.setShowEpisodes(
        "showId",
        List.of(
            new SpotifyClient.Episode(
                "targetEpisodeId", "Episode 2", Duration.ofMinutes(10), LocalDate.of(2021, 3, 28)),
            new SpotifyClient.Episode(
                "siblingEpisode", "Episode 1", Duration.ofMinutes(8), LocalDate.of(2021, 3, 21))));

    var body = new SyncSpotifyRequest(List.of("targetEpisodeId"), false);

    // act
    var episodesAdded = service.syncSpotify(new RequestContext(user), body);

    // assert
    assertThat(episodesAdded.episodesAdded()).isEqualTo(1);

    var items = queryUserItems(user);
    assertThat(items.stream().flatMap(item -> Stream.ofNullable(item.getSpotifyEpisodeId())))
        .containsExactly("targetEpisodeId");
  }

  @Test
  void syncSpotifyShouldNotBackfillWhenFlagIsNull() throws Exception {
    // arrange
    fakeSpotifyClient.setEpisodeDetails(
        "target",
        "Target",
        "show",
        "Show",
        "image",
        Duration.ofMinutes(10),
        LocalDate.of(2021, 3, 28));
    fakeSpotifyClient.setShowEpisodes(
        "show",
        List.of(
            new SpotifyClient.Episode(
                "sibling", "Sibling", Duration.ofMinutes(8), LocalDate.of(2021, 3, 21))));
    var request = new SyncSpotifyRequest(List.of("target"), null);

    // act
    var response = service.syncSpotify(new RequestContext("alice"), request);
    var repeated = service.syncSpotify(new RequestContext("alice"), request);

    // assert
    assertThat(response.episodesAdded()).isEqualTo(1);
    assertThat(repeated.episodesAdded()).isZero();
    assertThat(
            queryUserItems("alice").stream()
                .flatMap(item -> Stream.ofNullable(item.getSpotifyEpisodeId())))
        .containsExactly("target");
  }

  private List<ImmersionTrackerItem> queryUserItems(String user) {
    return immersionTrackerTable
        .query(
            QueryEnhancedRequest.builder()
                .queryConditional(
                    QueryConditional.keyEqualTo(
                        Key.builder().partitionValue(ImmersionTrackerItem.formatPk(user)).build()))
                .build())
        .items()
        .stream()
        .toList();
  }
}
