package com.jordansimsmith.tcginventory.games.api;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.tcginventory.TcgInventoryFactory;
import com.jordansimsmith.tcginventory.games.client.FindGamesRequest;

public class FindGamesHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public FindGamesHandler() {
    var factory = TcgInventoryFactory.create();
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .get("/games", FindGamesRequest.class, factory.gamesService()::findGames, 200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
