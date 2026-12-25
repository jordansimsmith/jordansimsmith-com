package com.jordansimsmith.immersiontracker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SyncMoviesHandler
    implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {
  private static final Logger LOGGER = LoggerFactory.getLogger(SyncMoviesHandler.class);
  private final ObjectMapper mapper;
  private final RequestContextFactory contextFactory;
  private final HttpResponseFactory responseFactory;
  private final ImmersionTrackerService service;

  public SyncMoviesHandler() {
    this(ImmersionTrackerFactory.create());
  }

  @VisibleForTesting
  SyncMoviesHandler(ImmersionTrackerFactory factory) {
    mapper = factory.objectMapper();
    contextFactory = factory.requestContextFactory();
    responseFactory = factory.httpResponseFactory();
    service = factory.immersionTrackerService();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {
    try {
      return doHandleRequest(event);
    } catch (Exception e) {
      LOGGER.error("Error processing request", e);
      throw new RuntimeException(e);
    }
  }

  private APIGatewayV2HTTPResponse doHandleRequest(APIGatewayV2HTTPEvent event) throws Exception {
    return responseFactory.ok(
        service.syncMovies(
            contextFactory.createCtx(event),
            mapper.readValue(event.getBody(), SyncMoviesRequest.class)));
  }
}
