package com.jordansimsmith.tcginventory.orders.api;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.tcginventory.TcgInventoryFactory;
import com.jordansimsmith.tcginventory.orders.client.ConfirmOrderRequest;

public class ConfirmOrderHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public ConfirmOrderHandler() {
    var factory = TcgInventoryFactory.create();
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .post(
                "/orders/{order_id}/confirm",
                ConfirmOrderRequest.class,
                factory.orderService()::confirmOrder,
                202)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
