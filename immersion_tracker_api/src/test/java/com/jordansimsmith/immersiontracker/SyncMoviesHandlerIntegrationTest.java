package com.jordansimsmith.immersiontracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.Movie;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import com.jordansimsmith.immersiontracker.client.SyncMoviesResponse;
import com.jordansimsmith.immersiontracker.server.ImmersionTrackerItem;
import com.jordansimsmith.immersiontracker.server.TmdbClient;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.FakeClock;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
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
public class SyncMoviesHandlerIntegrationTest {
  private FakeClock clock;
  private ObjectMapper objectMapper;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private FakeTmdbClient fakeTmdbClient;

  private SyncMoviesHandler syncMoviesHandler;
  private ImmersionTrackerService service;
  private ImmersionTrackerApiHandler apiHandler;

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
    objectMapper = factory.objectMapper();
    immersionTrackerTable = factory.immersionTrackerTable();
    fakeTmdbClient = factory.fakeTmdbClient();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    syncMoviesHandler = new SyncMoviesHandler(factory);
    service = factory.immersionTrackerService();
    apiHandler = new ImmersionTrackerApiHandler(factory);
  }

  @Test
  void handleRequestShouldSyncMovies() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeTmdbClient.addMovie(new TmdbClient.Movie(1, "My Movie", "image1", Duration.ofMinutes(120)));
    fakeTmdbClient.addMovie(
        new TmdbClient.Movie(2, "Another Movie", "image2", Duration.ofMinutes(90)));

    var movie1 = new Movie("movie1", 1);
    var movie2 = new Movie("movie2", 2);
    var movies = List.of(movie1, movie2);
    var body = objectMapper.writeValueAsString(new SyncMoviesRequest(movies));

    // act
    var authHeader =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":password").getBytes(StandardCharsets.UTF_8));
    var req =
        APIGatewayV2HTTPEvent.builder()
            .withHeaders(Map.of("Authorization", authHeader))
            .withBody(body)
            .build();
    var result = service.syncMovies(new RequestContext(user), new SyncMoviesRequest(movies));
    var res = syncMoviesHandler.handleRequest(req, null);

    var sharedRes =
        apiHandler.handleRequest(
            new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withResource("/syncmovies")
                .withHeaders(Map.of("Authorization", authHeader))
                .withBody(body),
            null);

    // assert
    assertThat(sharedRes.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(sharedRes.getBody(), SyncMoviesResponse.class).moviesAdded())
        .isZero();
    assertThat(res.getStatusCode()).isEqualTo(200);
    assertThat(res.getHeaders()).containsEntry("Content-Type", "application/json; charset=utf-8");

    var moviesAdded = objectMapper.readValue(res.getBody(), SyncMoviesResponse.class);
    assertThat(result.moviesAdded()).isEqualTo(2);
    assertThat(moviesAdded.moviesAdded()).isZero();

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
  void handleRequestShouldSkipDuplicateMovies() throws Exception {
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
    var body = objectMapper.writeValueAsString(new SyncMoviesRequest(movies));

    // act
    var authHeader =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":password").getBytes(StandardCharsets.UTF_8));
    var req =
        APIGatewayV2HTTPEvent.builder()
            .withHeaders(Map.of("Authorization", authHeader))
            .withBody(body)
            .build();
    var result = service.syncMovies(new RequestContext(user), new SyncMoviesRequest(movies));
    var res = syncMoviesHandler.handleRequest(req, null);

    var sharedRes =
        apiHandler.handleRequest(
            new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withResource("/syncmovies")
                .withHeaders(Map.of("Authorization", authHeader))
                .withBody(body),
            null);

    // assert
    assertThat(sharedRes.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(sharedRes.getBody(), SyncMoviesResponse.class).moviesAdded())
        .isZero();
    assertThat(res.getStatusCode()).isEqualTo(200);

    var moviesAdded = objectMapper.readValue(res.getBody(), SyncMoviesResponse.class);
    assertThat(result.moviesAdded()).isZero();
    assertThat(moviesAdded.moviesAdded()).isZero();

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
  void handleRequestShouldRejectMissingTmdbId() {
    // arrange
    var user = "alice";
    var authHeader =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":password").getBytes(StandardCharsets.UTF_8));
    var req =
        APIGatewayV2HTTPEvent.builder()
            .withHeaders(Map.of("Authorization", authHeader))
            .withBody(
                """
                {
                  "movies": [
                    {
                      "file_name": "movie1"
                    }
                  ]
                }
                """)
            .build();

    // act & assert
    assertThatThrownBy(() -> syncMoviesHandler.handleRequest(req, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("tmdb_id must be positive");
  }
}
