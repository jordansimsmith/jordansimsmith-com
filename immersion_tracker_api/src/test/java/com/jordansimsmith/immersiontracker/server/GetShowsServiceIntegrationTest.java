package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.service.RequestContext;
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
public class GetShowsServiceIntegrationTest {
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

    immersionTrackerTable = factory.immersionTrackerTable();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void findShowsShouldGetShows() throws Exception {
    // arrange
    var user = "alice";
    var episode1 = ImmersionTrackerItem.createEpisode(user, "show1", "episode1", Instant.EPOCH);
    var show1 = ImmersionTrackerItem.createShow(user, "show1");
    show1.setTvdbId(123);
    show1.setTvdbName("my show");
    show1.setTvdbImage("my image");
    var show2 = ImmersionTrackerItem.createShow(user, "show2");

    immersionTrackerTable.putItem(episode1);
    immersionTrackerTable.putItem(show1);
    immersionTrackerTable.putItem(show2);

    // act
    var shows = service.findShows(new RequestContext(user), new FindShowsRequest());

    // assert
    assertThat(service.findShows(new RequestContext("bob"), new FindShowsRequest()).shows())
        .isEmpty();
    assertThat(shows).isNotNull();
    assertThat(shows.shows()).hasSize(2);
    assertThat(shows.shows().get(0).folderName()).isEqualTo("show1");
    assertThat(shows.shows().get(0).tvdbId()).isEqualTo(123);
    assertThat(shows.shows().get(0).tvdbName()).isEqualTo("my show");
    assertThat(shows.shows().get(0).tvdbImage()).isEqualTo("my image");
    assertThat(shows.shows().get(1).folderName()).isEqualTo("show2");
    assertThat(shows.shows().get(1).tvdbId()).isNull();
    assertThat(shows.shows().get(1).tvdbName()).isNull();
    assertThat(shows.shows().get(1).tvdbImage()).isNull();
  }
}
