package com.jordansimsmith.immersiontracker.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.UpdateShowRequest;
import com.jordansimsmith.service.RequestContext;
import java.time.Duration;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@Testcontainers
@NullMarked
public class UpdateShowServiceIntegrationTest {
  private FakeTvdbClient tvdbClient;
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

    tvdbClient = factory.fakeTvdbClient();
    immersionTrackerTable = factory.immersionTrackerTable();

    DynamoDbUtils.reset(factory.dynamoDbClient());

    service = factory.immersionTrackerService();
  }

  @Test
  void updateShowShouldUpdateShow() throws Exception {
    // arrange
    var user = "alice";
    var show1 = ImmersionTrackerItem.createShow(user, "show1");
    immersionTrackerTable.putItem(show1);

    var tvdbShow = new TvdbClient.Show(123, "my show", "my image", Duration.ofMinutes(45));
    tvdbClient.addShow(tvdbShow);

    var body = new UpdateShowRequest(Objects.requireNonNull(show1.getFolderName()), tvdbShow.id());
    // act
    service.updateShow(new RequestContext(user), body);

    // assert
    assertThat(
            service
                .findShows(new RequestContext(user), new FindShowsRequest())
                .shows()
                .get(0)
                .tvdbName())
        .isEqualTo("my show");

    var updatedShow =
        immersionTrackerTable.getItem(
            Key.builder()
                .partitionValue(ImmersionTrackerItem.formatPk(user))
                .sortValue(
                    ImmersionTrackerItem.formatShowSk(
                        Objects.requireNonNull(show1.getFolderName())))
                .build());
    assertThat(updatedShow.getTvdbId()).isEqualTo(tvdbShow.id());
    assertThat(updatedShow.getTvdbName()).isEqualTo(tvdbShow.name());
    assertThat(updatedShow.getTvdbImage()).isEqualTo(tvdbShow.image());
    assertThat(updatedShow.getTvdbAverageRuntime()).isEqualTo(Duration.ofMinutes(45));
    assertThat(updatedShow.getVersion()).isEqualTo(2);
  }
}
