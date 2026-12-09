package com.jordansimsmith.tcgaccounting;

import static org.assertj.core.api.Assertions.assertThat;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.accounts.client.FinancialYear;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class TcgAccountingApiHandlerTest {
  @Test
  public void handleRequestShouldBindRoutesAndReturnOnlyYearMetadata() throws Exception {
    // arrange
    var mapper = new ObjectMapper();
    var year = new FinancialYear(2027, "2026-04-01", "2027-03-31", "2026-08-03", "empty");
    var service =
        new AccountsService() {
          @Override
          public FindFinancialYearsResponse findFinancialYears(
              RequestContext ctx, FindFinancialYearsRequest request) {
            assertThat(ctx.user()).isEqualTo("jordan");
            return new FindFinancialYearsResponse(2027, List.of(year));
          }

          @Override
          public FinancialYear getFinancialYear(
              RequestContext ctx, GetFinancialYearRequest request) {
            assertThat(ctx.user()).isEqualTo("jordan");
            assertThat(request.financialYear()).isEqualTo("2027");
            return year;
          }
        };
    var factory =
        new TcgAccountingFactory() {
          @Override
          public ObjectMapper objectMapper() {
            return mapper;
          }

          @Override
          public RequestContextFactory requestContextFactory() {
            return new RequestContextFactory();
          }

          @Override
          public HttpResponseFactory httpResponseFactory() {
            return new HttpResponseFactory.Builder(mapper)
                .withAllowedOrigin("https://tcg-accounting.jordansimsmith.com")
                .build();
          }

          @Override
          public AccountsService accountsService() {
            return service;
          }
        };
    var handler = new TcgAccountingApiHandler(factory);
    // act
    var list = handler.handleRequest(event("/financial-years", Map.of()), null);
    var detail =
        handler.handleRequest(
            event("/financial-years/{financial_year}", Map.of("financial_year", "2027")), null);
    // assert
    assertThat(list.getStatusCode()).isEqualTo(200);
    assertThat(mapper.readTree(list.getBody()).get("financial_years").get(0))
        .isEqualTo(mapper.valueToTree(year));
    assertThat(detail.getStatusCode()).isEqualTo(200);
    assertThat(mapper.readTree(detail.getBody())).isEqualTo(mapper.valueToTree(year));
    assertThat(detail.getHeaders())
        .containsEntry("Access-Control-Allow-Origin", "https://tcg-accounting.jordansimsmith.com");
  }

  private APIGatewayProxyRequestEvent event(String resource, Map<String, String> parameters) {
    return new APIGatewayProxyRequestEvent()
        .withHttpMethod("GET")
        .withResource(resource)
        .withHeaders(Map.of("Authorization", "Basic am9yZGFuOnBhc3N3b3Jk"))
        .withPathParameters(parameters);
  }
}
