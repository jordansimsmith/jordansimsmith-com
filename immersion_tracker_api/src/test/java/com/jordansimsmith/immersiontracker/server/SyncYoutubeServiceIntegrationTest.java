package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeRequest;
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
public class SyncYoutubeServiceIntegrationTest {
  private FakeClock clock;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private FakeYoutubeClient fakeYoutubeClient;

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
    fakeYoutubeClient = factory.fakeYoutubeClient();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void syncYoutubeShouldSyncYoutubeVideos() throws Exception {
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

    // act
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));

    // assert

    assertThat(result.videosAdded()).isEqualTo(2);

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
  void syncYoutubeShouldSkipDuplicateVideos() throws Exception {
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

    // act
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));

    // assert

    assertThat(result.videosAdded()).isZero();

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
  void syncYoutubeShouldNotDuplicateChannels() throws Exception {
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

    // act
    var result = service.syncYoutube(new RequestContext(user), new SyncYoutubeRequest(videoIds));

    // assert

    assertThat(result.videosAdded()).isEqualTo(2);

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
