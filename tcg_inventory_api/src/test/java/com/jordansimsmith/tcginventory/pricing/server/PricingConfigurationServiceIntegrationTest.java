package com.jordansimsmith.tcginventory.pricing.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.pricing.client.GetPricingRequest;
import com.jordansimsmith.tcginventory.pricing.client.UpdatePricingRequest;
import java.math.BigDecimal;
import java.util.Map;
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
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

@Testcontainers
public class PricingConfigurationServiceIntegrationTest {
  private static final String TABLE_NAME = "pricing_configuration_test";
  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  private static DynamoDbClient dynamoDbClient;
  private static DynamoDbTable<PricingItem> pricingTable;
  private GetPricingService getPricingService;
  private UpdatePricingService updatePricingService;

  @BeforeAll
  static void setUpBeforeClass() {
    dynamoDbClient =
        DynamoDbClient.builder()
            .endpointOverride(dynamoDbContainer.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    var enhancedClient = DynamoDbEnhancedClient.builder().dynamoDbClient(dynamoDbClient).build();
    pricingTable = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(PricingItem.class));
    DynamoDbUtils.createTable(dynamoDbClient, pricingTable);
  }

  @AfterAll
  static void tearDownAfterClass() {
    dynamoDbClient.close();
  }

  @BeforeEach
  void setUp() {
    DynamoDbUtils.reset(dynamoDbClient);
    var repository = new PricingRepository(pricingTable);
    getPricingService = new GetPricingService(repository);
    updatePricingService = new UpdatePricingService(repository);
  }

  @Test
  void pricingServicesShouldReadDefaultSaveNormalizeAndReadBackFloor() throws Exception {
    // arrange
    var ctx = new RequestContext("jordan");

    // act
    var defaultResponse = getPricingService.getPricing(ctx, new GetPricingRequest());
    var updateResponse =
        updatePricingService.updatePricing(ctx, new UpdatePricingRequest(new BigDecimal("1.2")));
    var getResponse = getPricingService.getPricing(ctx, new GetPricingRequest());

    // assert
    assertThat(defaultResponse.priceFloor()).isEqualTo("0.25");
    assertThat(updateResponse.priceFloor()).isEqualTo("1.20");
    assertThat(getResponse.priceFloor()).isEqualTo("1.20");
    assertThat(dynamoDbClient.getItem(getPricingItemRequest("jordan")).item())
        .containsEntry("user", AttributeValue.fromS("jordan"))
        .containsEntry("price_floor", AttributeValue.fromS("1.20"));
  }

  @Test
  void updatePricingShouldPreserveFloorWhenNoFloorIsProvided() throws Exception {
    // arrange
    var ctx = new RequestContext("jordan");
    updatePricingService.updatePricing(ctx, new UpdatePricingRequest(new BigDecimal("0.50")));

    // act
    var response = updatePricingService.updatePricing(ctx, new UpdatePricingRequest(null));

    // assert
    assertThat(response.priceFloor()).isEqualTo("0.50");
    assertThat(dynamoDbClient.getItem(getPricingItemRequest("jordan")).item())
        .containsEntry("price_floor", AttributeValue.fromS("0.50"));
  }

  @Test
  void updatePricingShouldRejectNegativeAndOverPrecisionValuesWithoutWriting() throws Exception {
    // arrange
    var ctx = new RequestContext("jordan");
    updatePricingService.updatePricing(ctx, new UpdatePricingRequest(new BigDecimal("0.50")));

    // act & assert
    assertThatThrownBy(
            () ->
                updatePricingService.updatePricing(
                    ctx, new UpdatePricingRequest(new BigDecimal("-0.01"))))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("price_floor must be a nonnegative decimal with at most two places");
    assertThatThrownBy(
            () ->
                updatePricingService.updatePricing(
                    ctx, new UpdatePricingRequest(new BigDecimal("0.001"))))
        .isInstanceOf(BadRequestException.class)
        .hasMessage("price_floor must be a nonnegative decimal with at most two places");
    assertThat(dynamoDbClient.getItem(getPricingItemRequest("jordan")).item())
        .containsEntry("price_floor", AttributeValue.fromS("0.50"));
  }

  @Test
  void pricingShouldBeIsolatedByUserAndPreserveUnmappedAttributes() throws Exception {
    // arrange
    dynamoDbClient.putItem(
        PutItemRequest.builder()
            .tableName(TABLE_NAME)
            .item(
                Map.of(
                    "pk", AttributeValue.fromS("USER#jordan"),
                    "sk", AttributeValue.fromS("PRICING"),
                    "user", AttributeValue.fromS("jordan"),
                    "other_attribute", AttributeValue.fromS("preserved")))
            .build());

    // act
    var jordanResponse =
        updatePricingService.updatePricing(
            new RequestContext("jordan"), new UpdatePricingRequest(new BigDecimal("0.75")));
    var aliceResponse =
        getPricingService.getPricing(new RequestContext("alice"), new GetPricingRequest());

    // assert
    assertThat(jordanResponse.priceFloor()).isEqualTo("0.75");
    assertThat(aliceResponse.priceFloor()).isEqualTo("0.25");
    assertThat(dynamoDbClient.getItem(getPricingItemRequest("jordan")).item())
        .containsEntry("other_attribute", AttributeValue.fromS("preserved"));
    assertThat(dynamoDbClient.getItem(getPricingItemRequest("alice")).item()).isEmpty();
  }

  private GetItemRequest getPricingItemRequest(String user) {
    return GetItemRequest.builder()
        .tableName(TABLE_NAME)
        .key(
            Map.of(
                "pk", AttributeValue.fromS("USER#" + user),
                "sk", AttributeValue.fromS("PRICING")))
        .consistentRead(true)
        .build();
  }
}
