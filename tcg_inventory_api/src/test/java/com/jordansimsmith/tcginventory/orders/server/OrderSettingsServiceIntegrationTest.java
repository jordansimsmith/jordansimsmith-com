package com.jordansimsmith.tcginventory.orders.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.orders.client.GetOrderSettingsRequest;
import com.jordansimsmith.tcginventory.orders.client.UpdateOrderSettingsRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Testcontainers
public class OrderSettingsServiceIntegrationTest {
  private static final String TABLE_NAME = "order_settings_test";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  private static DynamoDbClient dynamoDbClient;
  private static DynamoDbTable<OrderSettingsItem> settingsTable;
  private GetOrderSettingsService getService;
  private UpdateOrderSettingsService updateService;

  @BeforeAll
  static void setUpBeforeClass() {
    dynamoDbClient =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    var enhancedClient = DynamoDbEnhancedClient.builder().dynamoDbClient(dynamoDbClient).build();
    settingsTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(OrderSettingsItem.class));
    DynamoDbUtils.createTable(dynamoDbClient, settingsTable);
  }

  @AfterAll
  static void tearDownAfterClass() {
    dynamoDbClient.close();
  }

  @BeforeEach
  void setUp() {
    DynamoDbUtils.reset(dynamoDbClient);
    var repository = new OrderSettingsRepository(settingsTable);
    getService = new GetOrderSettingsService(repository);
    updateService = new UpdateOrderSettingsService(repository);
  }

  @Test
  void getOrderSettingsShouldReturnNullWhenUnconfigured() throws Exception {
    // act
    var response =
        getService.getOrderSettings(new RequestContext("jordan"), new GetOrderSettingsRequest());

    // assert
    assertThat(response.trackOrdersAfter()).isNull();
  }

  @Test
  void updateOrderSettingsShouldPersistCutoffAndIgnoreMissingCutoff() throws Exception {
    // arrange
    var ctx = new RequestContext("jordan");

    // act
    updateService.updateOrderSettings(ctx, new UpdateOrderSettingsRequest(1723363200L));
    var saved = getService.getOrderSettings(ctx, new GetOrderSettingsRequest());
    updateService.updateOrderSettings(ctx, new UpdateOrderSettingsRequest(null));
    var unchanged = getService.getOrderSettings(ctx, new GetOrderSettingsRequest());

    // assert
    assertThat(saved.trackOrdersAfter()).isEqualTo(1723363200L);
    assertThat(unchanged.trackOrdersAfter()).isEqualTo(1723363200L);
  }

  @Test
  void orderSettingsShouldRemainIsolatedByUser() throws Exception {
    // arrange
    updateService.updateOrderSettings(
        new RequestContext("jordan"), new UpdateOrderSettingsRequest(1723363200L));

    // act
    var jordan =
        getService.getOrderSettings(new RequestContext("jordan"), new GetOrderSettingsRequest());
    var alice =
        getService.getOrderSettings(new RequestContext("alice"), new GetOrderSettingsRequest());

    // assert
    assertThat(jordan.trackOrdersAfter()).isEqualTo(1723363200L);
    assertThat(alice.trackOrdersAfter()).isNull();
  }
}
