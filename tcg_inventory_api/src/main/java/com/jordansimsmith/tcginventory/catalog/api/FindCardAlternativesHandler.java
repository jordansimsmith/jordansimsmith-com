package com.jordansimsmith.tcginventory.catalog.api;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.tcginventory.TcgInventoryFactory;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;

public class FindCardAlternativesHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public FindCardAlternativesHandler() {
    var factory = TcgInventoryFactory.create();
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .get(
                "/catalog/cards/{external_id}/alternatives",
                FindCardAlternativesRequest.class,
                factory.catalogService()::findCardAlternatives,
                200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
