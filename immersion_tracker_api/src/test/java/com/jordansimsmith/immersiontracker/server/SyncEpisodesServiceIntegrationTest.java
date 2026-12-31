package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.Episode;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesRequest;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.FakeClock;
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
public class SyncEpisodesServiceIntegrationTest {
  private FakeClock clock;
  private DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;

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

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void syncEpisodesShouldSyncEpisodes() throws Exception {
    // arrange
    clock.setTime(Instant.ofEpochMilli(123_000));
    var user = "alice";
    var episode1 = ImmersionTrackerItem.createEpisode(user, "show1", "episode1", Instant.EPOCH);
    var episode2 = ImmersionTrackerItem.createEpisode(user, "show2", "episode1", Instant.EPOCH);
    var show1 = ImmersionTrackerItem.createShow(user, "show1");
    immersionTrackerTable.putItem(episode1);
    immersionTrackerTable.putItem(episode2);
    immersionTrackerTable.putItem(show1);

    var episode3 = new Episode("show1", "episode1");
    var episode4 = new Episode("show1", "episode2");
    var episode5 = new Episode("show2", "episode2");
    var episode6 = new Episode("show2", "episode3");
    var episodes = List.of(episode3, episode4, episode5, episode6);

    // act
    var episodesAdded =
        service.syncEpisodes(new RequestContext(user), new SyncEpisodesRequest(episodes));
    var repeated =
        service.syncEpisodes(new RequestContext(user), new SyncEpisodesRequest(episodes));

    // assert
    assertThat(episodesAdded.episodesAdded()).isEqualTo(3);
    assertThat(repeated.episodesAdded()).isZero();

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

    assertThat(items).contains(ImmersionTrackerItem.createShow(user, "show1"));
    assertThat(items)
        .contains(ImmersionTrackerItem.createEpisode(user, "show1", "episode1", Instant.EPOCH));
    assertThat(items)
        .contains(ImmersionTrackerItem.createEpisode(user, "show1", "episode2", clock.now()));

    assertThat(items).contains(ImmersionTrackerItem.createShow(user, "show2"));
    assertThat(items)
        .contains(ImmersionTrackerItem.createEpisode(user, "show2", "episode1", Instant.EPOCH));
    assertThat(items)
        .contains(ImmersionTrackerItem.createEpisode(user, "show2", "episode2", clock.now()));
    assertThat(items)
        .contains(ImmersionTrackerItem.createEpisode(user, "show2", "episode3", clock.now()));
  }
}
