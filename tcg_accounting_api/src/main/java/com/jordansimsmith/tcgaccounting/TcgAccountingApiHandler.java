package com.jordansimsmith.tcgaccounting;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.http.RequestBinding;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportRequest;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class TcgAccountingApiHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public TcgAccountingApiHandler() {
    this(TcgAccountingFactory.create());
  }

  public TcgAccountingApiHandler(TcgAccountingFactory factory) {
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .get(
                "/financial-years",
                FindFinancialYearsRequest.class,
                factory.accountsService()::findFinancialYears,
                200)
            .get(
                "/financial-years/{financial_year}",
                GetFinancialYearRequest.class,
                factory.accountsService()::getFinancialYear,
                200)
            .post(
                "/imports",
                RequestBinding.forType(CreateImportRequest.class).textBody("csv"),
                factory.importsService()::createImport,
                202)
            .get("/imports", FindImportsRequest.class, factory.importsService()::findImports, 200)
            .get(
                "/imports/{import_id}",
                GetImportRequest.class,
                factory.importsService()::getImport,
                200)
            .get(
                "/imports/{import_id}/rows",
                FindImportRowsRequest.class,
                factory.importsService()::findImportRows,
                200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, @Nullable Context context) {
    return handler.handleRequest(event, context);
  }
}
