package com.jordansimsmith.tcgaccounting;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.tcgaccounting.accounts.client.FindFinancialYearsRequest;
import com.jordansimsmith.tcgaccounting.accounts.client.GetFinancialYearRequest;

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
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
