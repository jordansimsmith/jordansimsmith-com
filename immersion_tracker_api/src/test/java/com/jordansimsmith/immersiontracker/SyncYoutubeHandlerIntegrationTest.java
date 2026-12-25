package com.jordansimsmith.immersiontracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeRequest;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeResponse;
import com.jordansimsmith.immersiontracker.server.ImmersionTrackerItem;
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
public class SyncYoutubeHandlerIntegrationTest {
  private FakeClock clock;
  private ObjectMapper objectMapper;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private FakeYoutubeClient fakeYoutubeClient;

  private SyncYoutubeHandler syncYoutubeHandler;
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
    fakeYoutubeClient = factory.fakeYoutubeClient();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    syncYoutubeHandler = new SyncYoutubeHandler(factory);
    service = factory.immersionTrackerService();
    apiHandler = new ImmersionTrackerApiHandler(factory);
  }

  @Test
  void handleRequestShouldSyncYoutubeVideos() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeYoutubeClient.setVideo(
        "dQw4w9WgXcQ",
        "Never Gonna Give You Up",
        "UCuAXFkgsw1L7xaCfnd5JJOw",
        "Rick Astley",
        Duration.ofMinutes(3).plusSeconds(32));
    fakeYoutubeClient.setChannel(
        "UCuAXFkgsw1L7xaCfnd5JJOw", "Rick Astley", "https://yt3.ggpht.com/rick-astley-thumbnail");
    fakeYoutubeClient.setVideo(
        "jNhQd1gUEFo",
        "Test Video",
        "UCTestChannel",
        "Test Channel",
        Duration.ofMinutes(5).plusSeconds(15));
    fakeYoutubeClient.setChannel(
        "UCTestChannel", "Test Channel", "https://yt3.ggpht.com/test-channel-thumbnail");

    var videoIds = List.of("dQw4w9WgXcQ", "jNhQd1gUEFo");
    var body = objectMapper.writeValueAsString(new SyncYoutubeRequest(videoIds));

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
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));
    var res = syncYoutubeHandler.handleRequest(req, null);

    var sharedRes =
        apiHandler.handleRequest(
            new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withResource("/syncyoutube")
                .withHeaders(Map.of("Authorization", authHeader))
                .withBody(body),
            null);

    // assert
    assertThat(sharedRes.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(sharedRes.getBody(), SyncYoutubeResponse.class).videosAdded())
        .isZero();
    assertThat(res.getStatusCode()).isEqualTo(200);
    assertThat(res.getHeaders()).containsEntry("Content-Type", "application/json; charset=utf-8");

    var videosAdded = objectMapper.readValue(res.getBody(), SyncYoutubeResponse.class);
    assertThat(result.videosAdded()).isEqualTo(2);
    assertThat(videosAdded.videosAdded()).isZero();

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

    assertThat(items).hasSize(4);

    var video1 =
        ImmersionTrackerItem.createYoutubeVideo(
            user,
            "UCuAXFkgsw1L7xaCfnd5JJOw",
            "dQw4w9WgXcQ",
            "Never Gonna Give You Up",
            Duration.ofMinutes(3).plusSeconds(32),
            clock.now());
    assertThat(items).contains(video1);

    var video2 =
        ImmersionTrackerItem.createYoutubeVideo(
            user,
            "UCTestChannel",
            "jNhQd1gUEFo",
            "Test Video",
            Duration.ofMinutes(5).plusSeconds(15),
            clock.now());
    assertThat(items).contains(video2);

    var channel1 =
        ImmersionTrackerItem.createYoutubeChannel(
            user,
            "UCuAXFkgsw1L7xaCfnd5JJOw",
            "Rick Astley",
            "https://yt3.ggpht.com/rick-astley-thumbnail");
    assertThat(items).contains(channel1);

    var channel2 =
        ImmersionTrackerItem.createYoutubeChannel(
            user, "UCTestChannel", "Test Channel", "https://yt3.ggpht.com/test-channel-thumbnail");
    assertThat(items).contains(channel2);
  }

  @Test
  void handleRequestShouldSkipDuplicateVideos() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeYoutubeClient.setVideo(
        "dQw4w9WgXcQ",
        "Never Gonna Give You Up",
        "UCuAXFkgsw1L7xaCfnd5JJOw",
        "Rick Astley",
        Duration.ofMinutes(3).plusSeconds(32));

    // Pre-populate with existing video
    var existingVideo =
        ImmersionTrackerItem.createYoutubeVideo(
            user,
            "UCuAXFkgsw1L7xaCfnd5JJOw",
            "dQw4w9WgXcQ",
            "Existing Title",
            Duration.ofMinutes(3).plusSeconds(30),
            Instant.EPOCH);
    immersionTrackerTable.putItem(existingVideo);

    var videoIds = List.of("dQw4w9WgXcQ");
    var body = objectMapper.writeValueAsString(new SyncYoutubeRequest(videoIds));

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
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));
    var res = syncYoutubeHandler.handleRequest(req, null);

    var sharedRes =
        apiHandler.handleRequest(
            new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withResource("/syncyoutube")
                .withHeaders(Map.of("Authorization", authHeader))
                .withBody(body),
            null);

    // assert
    assertThat(sharedRes.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(sharedRes.getBody(), SyncYoutubeResponse.class).videosAdded())
        .isZero();
    assertThat(res.getStatusCode()).isEqualTo(200);

    var videosAdded = objectMapper.readValue(res.getBody(), SyncYoutubeResponse.class);
    assertThat(result.videosAdded()).isZero();
    assertThat(videosAdded.videosAdded()).isZero();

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

    // Should still have only the original video
    assertThat(items).hasSize(1);
    assertThat(items.get(0)).isEqualTo(existingVideo);
  }

  @Test
  void handleRequestShouldNotDuplicateChannels() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";

    fakeYoutubeClient.setVideo(
        "video1",
        "Video 1",
        "UCTestChannel",
        "Test Channel",
        Duration.ofMinutes(5).plusSeconds(15));
    fakeYoutubeClient.setVideo(
        "video2",
        "Video 2",
        "UCTestChannel",
        "Test Channel",
        Duration.ofMinutes(3).plusSeconds(20));
    fakeYoutubeClient.setChannel(
        "UCTestChannel", "Test Channel", "https://yt3.ggpht.com/test-channel-thumbnail");

    var videoIds = List.of("video1", "video2");
    var body = objectMapper.writeValueAsString(new SyncYoutubeRequest(videoIds));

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
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));
    var res = syncYoutubeHandler.handleRequest(req, null);

    var sharedRes =
        apiHandler.handleRequest(
            new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withResource("/syncyoutube")
                .withHeaders(Map.of("Authorization", authHeader))
                .withBody(body),
            null);

    // assert
    assertThat(sharedRes.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(sharedRes.getBody(), SyncYoutubeResponse.class).videosAdded())
        .isZero();
    assertThat(res.getStatusCode()).isEqualTo(200);

    var videosAdded = objectMapper.readValue(res.getBody(), SyncYoutubeResponse.class);
    assertThat(result.videosAdded()).isEqualTo(2);
    assertThat(videosAdded.videosAdded()).isZero();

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

    assertThat(items).hasSize(3);

    var video1 =
        ImmersionTrackerItem.createYoutubeVideo(
            user,
            "UCTestChannel",
            "video1",
            "Video 1",
            Duration.ofMinutes(5).plusSeconds(15),
            clock.now());
    assertThat(items).contains(video1);

    var video2 =
        ImmersionTrackerItem.createYoutubeVideo(
            user,
            "UCTestChannel",
            "video2",
            "Video 2",
            Duration.ofMinutes(3).plusSeconds(20),
            clock.now());
    assertThat(items).contains(video2);

    var channel =
        ImmersionTrackerItem.createYoutubeChannel(
            user, "UCTestChannel", "Test Channel", "https://yt3.ggpht.com/test-channel-thumbnail");
    assertThat(items).contains(channel);
  }
}
