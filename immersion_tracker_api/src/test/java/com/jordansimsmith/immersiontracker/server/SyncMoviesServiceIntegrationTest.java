package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.Movie;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
public class SyncMoviesServiceIntegrationTest {
  private FakeClock clock;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private FakeTmdbClient fakeTmdbClient;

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
    fakeTmdbClient = factory.fakeTmdbClient();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void syncMoviesShouldSyncMovies() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeTmdbClient.addMovie(new TmdbClient.Movie(1, "My Movie", "image1", Duration.ofMinutes(120)));
    fakeTmdbClient.addMovie(
        new TmdbClient.Movie(2, "Another Movie", "image2", Duration.ofMinutes(90)));

    var movie1 = new Movie("movie1", 1);
    var movie2 = new Movie("movie2", 2);
    var movies = List.of(movie1, movie2);

    // act
    var result = service.syncMovies(new RequestContext(user), new SyncMoviesRequest(movies));

    // assert

    assertThat(result.moviesAdded()).isEqualTo(2);

    var items =
        immersionTrackerTable
            .query(
                QueryEnhancedRequest.builder()
                    .queryConditional(
                        QueryConditional.keyEqualTo(
                            Key.builder()
                                .partitionValue(ImmersionTrackerItem.formatPk(user))
                                .build()))
                    .build())
            .items()
            .stream()
            .toList();

    assertThat(items).hasSize(2);

    var movieItem1 =
        ImmersionTrackerItem.createMovie(
            user, "movie1", 1, "My Movie", "image1", Duration.ofMinutes(120), clock.now());
    var movieItem2 =
        ImmersionTrackerItem.createMovie(
            user, "movie2", 2, "Another Movie", "image2", Duration.ofMinutes(90), clock.now());

    assertThat(items).contains(movieItem1);
    assertThat(items).contains(movieItem2);
  }

  @Test
  void syncMoviesShouldSkipDuplicateMovies() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeTmdbClient.addMovie(new TmdbClient.Movie(1, "My Movie", "image1", Duration.ofMinutes(120)));

    var existingMovie =
        ImmersionTrackerItem.createMovie(
            user,
            "movie1",
            1,
            "Existing Movie",
            "existing-image",
            Duration.ofMinutes(120),
            Instant.EPOCH);
    immersionTrackerTable.putItem(existingMovie);

    var movies = List.of(new Movie("movie1", 1));

    // act
    var result = service.syncMovies(new RequestContext(user), new SyncMoviesRequest(movies));

    // assert

    assertThat(result.moviesAdded()).isZero();

    var items =
        immersionTrackerTable
            .query(
                QueryEnhancedRequest.builder()
                    .queryConditional(
                        QueryConditional.keyEqualTo(
                            Key.builder()
                                .partitionValue(ImmersionTrackerItem.formatPk(user))
                                .build()))
                    .build())
            .items()
            .stream()
            .toList();

    assertThat(items).hasSize(1);
    assertThat(items.get(0)).isEqualTo(existingMovie);
  }

  @Test
  void syncMoviesShouldRejectNonpositiveTmdbId() {
    // arrange
    var user = "alice";
    var request = new SyncMoviesRequest(List.of(new Movie("movie1", 0)));

    // act & assert
    assertThatThrownBy(() -> service.syncMovies(new RequestContext(user), request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("tmdb_id must be positive");
  }
}
