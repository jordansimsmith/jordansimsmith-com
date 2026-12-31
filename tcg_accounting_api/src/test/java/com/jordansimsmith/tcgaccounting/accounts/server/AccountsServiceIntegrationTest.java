package com.jordansimsmith.tcgaccounting.accounts.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import com.jordansimsmith.time.FakeClock;
import java.time.Instant;
import java.util.HashMap;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.AfterEach;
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

@Testcontainers
@NullMarked
public class AccountsServiceIntegrationTest {
  @Container private final DynamoDbContainer container = new DynamoDbContainer();
  private DynamoDbClient client;
  private DynamoDbTable<FinancialYearItem> table;
  private FindFinancialYearsService findService;
  private GetFinancialYearService getService;

  @BeforeEach
  public void setUp() {
    client =
        DynamoDbClient.builder()
            .endpointOverride(container.getEndpoint())
            .region(Region.AP_SOUTHEAST_2)
            .build();
    var enhanced = DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    table = enhanced.table("tcg_accounting_test", TableSchema.fromBean(FinancialYearItem.class));
    DynamoDbUtils.createTable(client, table);
    var clock = new FakeClock();
    clock.setTime(Instant.parse("2026-12-09T00:00:00Z"));
    var years = new FinancialYears(clock);
    var repository = new AccountsRepository(table);
    findService = new FindFinancialYearsService(repository, years);
    getService = new GetFinancialYearService(repository, years);
  }

  @AfterEach
  public void tearDown() {
    client.close();
  }

  @Test
  public void readsShouldReturnCurrentEmptyYearWithoutWritingRecords() throws Exception {
    // arrange
    var ctx = new RequestContext("jordan");
    // act
    var response = findService.findFinancialYears(ctx, new FindFinancialYearsRequest());
    var detail = getService.getFinancialYear(ctx, new GetFinancialYearRequest("2027"));
    // assert
    assertThat(response.currentFinancialYear()).isEqualTo(2027);
    assertThat(response.financialYears()).containsExactly(detail);
    assertThat(detail.status()).isEqualTo("empty");
    assertThat(table.scan().items().stream().toList()).isEmpty();
  }

  @Test
  public void findFinancialYearsShouldDeduplicateCurrentYearAndIsolateUsers() throws Exception {
    // arrange
    table.putItem(FinancialYearItem.create("jordan", 2027));
    table.putItem(FinancialYearItem.create("jordan", 2029));
    table.putItem(FinancialYearItem.create("alice", 2028));
    // act
    var jordan =
        findService.findFinancialYears(
            new RequestContext("jordan"), new FindFinancialYearsRequest());
    var alice =
        findService.findFinancialYears(
            new RequestContext("alice"), new FindFinancialYearsRequest());
    // assert
    assertThat(jordan.financialYears()).extracting("financialYear").containsExactly(2029, 2027);
    assertThat(alice.financialYears()).extracting("financialYear").containsExactly(2028, 2027);
    assertThat(
            getService
                .getFinancialYear(new RequestContext("jordan"), new GetFinancialYearRequest("2029"))
                .financialYear())
        .isEqualTo(2029);
    assertThatThrownBy(
            () ->
                getService.getFinancialYear(
                    new RequestContext("alice"), new GetFinancialYearRequest("2029")))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  public void findFinancialYearsShouldReadEveryDynamoDbPage() throws Exception {
    // arrange
    for (var year = 2028; year <= 2033; year++) {
      var item =
          new HashMap<>(
              table.tableSchema().itemToMap(FinancialYearItem.create("jordan", year), true));
      item.put("padding", AttributeValue.fromS("x".repeat(250_000)));
      client.putItem(request -> request.tableName(table.tableName()).item(item));
    }
    // act
    var response =
        findService.findFinancialYears(
            new RequestContext("jordan"), new FindFinancialYearsRequest());
    // assert
    assertThat(response.financialYears())
        .extracting("financialYear")
        .containsExactly(2033, 2032, 2031, 2030, 2029, 2028, 2027);
  }

  @Test
  public void getFinancialYearShouldRejectMalformedAndUnavailableYears() {
    // arrange
    var ctx = new RequestContext("jordan");
    // act
    // assert
    for (var invalid : new String[] {"FY2027", "27", "2027.0", "-2027"}) {
      assertThatThrownBy(
              () -> getService.getFinancialYear(ctx, new GetFinancialYearRequest(invalid)))
          .isInstanceOf(BadRequestException.class);
    }
    assertThatThrownBy(() -> getService.getFinancialYear(ctx, new GetFinancialYearRequest("2028")))
        .isInstanceOf(NotFoundException.class);
  }
}
