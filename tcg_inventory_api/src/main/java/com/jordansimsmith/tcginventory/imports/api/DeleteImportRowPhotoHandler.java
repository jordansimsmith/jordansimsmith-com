package com.jordansimsmith.tcginventory.imports.api;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.tcginventory.TcgInventoryFactory;
import com.jordansimsmith.tcginventory.imports.client.DeleteImportRowPhotoRequest;

public class DeleteImportRowPhotoHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public DeleteImportRowPhotoHandler() {
    var factory = TcgInventoryFactory.create();
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .delete(
                "/imports/{import_id}/rows/{position}/photos/{photo_id}",
                DeleteImportRowPhotoRequest.class,
                factory.importService()::deleteImportRowPhoto,
                200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
