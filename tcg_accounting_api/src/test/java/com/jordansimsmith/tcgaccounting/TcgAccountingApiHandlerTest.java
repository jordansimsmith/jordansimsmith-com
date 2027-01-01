package com.jordansimsmith.tcgaccounting;

import static org.assertj.core.api.Assertions.assertThat;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent.ProxyRequestContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.accounts.client.FinancialYear;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.FindTransactionsResponse;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportResponse;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportResponse;
import com.jordansimsmith.tcgaccounting.imports.client.ImportStatus;
import com.jordansimsmith.tcgaccounting.imports.client.ImportsService;
import com.jordansimsmith.tcgaccounting.imports.server.ProcessImportMessageHandler;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class TcgAccountingApiHandlerTest {
  @Test
  public void handleRequestShouldBindRoutesAndReturnOnlyYearMetadata() throws Exception {
    // arrange
    var mapper = new ObjectMapper();
    var year = new FinancialYear(2027, "2026-04-01", "2027-03-31", "2026-08-03", "empty");
    var service =
        new AccountsService() {
          @Override
          public FindTransactionsResponse findTransactions(
              RequestContext ctx, FindTransactionsRequest request) {
            return new FindTransactionsResponse(List.of());
          }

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
          public ProcessImportMessageHandler processImportMessageHandler() {
            throw new UnsupportedOperationException();
          }

          @Override
          public ImportsService importsService() {
            return new ImportsService() {
              @Override
              public CreateImportResponse createImport(
                  RequestContext ctx, CreateImportRequest request) {
                assertThat(ctx.user()).isEqualTo("jordan");
                assertThat(request.csv()).isEqualTo("raw csv");
                assertThat(request.filename()).isEqualTo("bank.csv");
                return new CreateImportResponse("import");
              }

              @Override
              public FindImportsResponse findImports(
                  RequestContext ctx, FindImportsRequest request) {
                return new FindImportsResponse(List.of(), "import", null);
              }

              @Override
              public GetImportResponse getImport(RequestContext ctx, GetImportRequest request) {
                assertThat(request.importId()).isEqualTo("import");
                return new GetImportResponse(
                    "import",
                    "bank.csv",
                    7,
                    null,
                    ImportStatus.QUEUED,
                    null,
                    null,
                    null,
                    null,
                    0,
                    1,
                    1);
              }

              @Override
              public FindImportRowsResponse findImportRows(
                  RequestContext ctx, FindImportRowsRequest request) {
                assertThat(request.importId()).isEqualTo("import");
                return new FindImportRowsResponse(List.of(), null);
              }
            };
          }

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
    var upload =
        handler.handleRequest(
            event("/imports", Map.of())
                .withHttpMethod("POST")
                .withQueryStringParameters(Map.of("filename", "bank.csv"))
                .withBody("raw csv"),
            null);
    var imports = handler.handleRequest(event("/imports", Map.of()), null);
    var metadata =
        handler.handleRequest(event("/imports/{import_id}", Map.of("import_id", "import")), null);
    var rows =
        handler.handleRequest(
            event("/imports/{import_id}/rows", Map.of("import_id", "import")), null);
    // assert
    assertThat(upload.getStatusCode()).isEqualTo(202);
    assertThat(mapper.readTree(upload.getBody()).get("import_id").asText()).isEqualTo("import");
    assertThat(imports.getStatusCode()).isEqualTo(200);
    assertThat(metadata.getStatusCode()).isEqualTo(200);
    assertThat(mapper.readTree(metadata.getBody()).get("status").asText()).isEqualTo("queued");
    assertThat(rows.getStatusCode()).isEqualTo(200);
    assertThat(list.getStatusCode()).isEqualTo(200);
    assertThat(mapper.readTree(list.getBody()).get("financial_years").get(0))
        .isEqualTo(mapper.valueToTree(year));
    assertThat(detail.getStatusCode()).isEqualTo(200);
    assertThat(mapper.readTree(detail.getBody())).isEqualTo(mapper.valueToTree(year));
    assertThat(detail.getHeaders())
        .containsEntry("Access-Control-Allow-Origin", "https://tcg-accounting.jordansimsmith.com");
  }

  private APIGatewayProxyRequestEvent event(String resource, Map<String, String> parameters) {
    var requestContext = new ProxyRequestContext();
    requestContext.setAuthorizer(Map.of("principalId", "jordan"));
    return new APIGatewayProxyRequestEvent()
        .withHttpMethod("GET")
        .withResource(resource)
        .withRequestContext(requestContext)
        .withPathParameters(parameters);
  }
}
