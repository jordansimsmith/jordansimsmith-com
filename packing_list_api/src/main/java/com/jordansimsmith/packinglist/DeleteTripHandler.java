package com.jordansimsmith.packinglist;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.annotations.VisibleForTesting;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class DeleteTripHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {

  private static final Logger LOGGER = LoggerFactory.getLogger(DeleteTripHandler.class);

  @VisibleForTesting
  record ErrorResponse(@JsonProperty("message") String message) {}

  private final RequestContextFactory requestContextFactory;
  private final HttpResponseFactory httpResponseFactory;
  private final DynamoDbTable<PackingListItem> packingListTable;

  public DeleteTripHandler() {
    this(PackingListFactory.create());
  }

  @VisibleForTesting
  DeleteTripHandler(PackingListFactory factory) {
    this.requestContextFactory = factory.requestContextFactory();
    this.httpResponseFactory = factory.httpResponseFactory();
    this.packingListTable = factory.packingListTable();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, @Nullable Context context) {
    try {
      return doHandleRequest(event);
    } catch (Exception e) {
      LOGGER.error("error processing delete trip request", e);
      throw new RuntimeException(e);
    }
  }

  private APIGatewayV2HTTPResponse doHandleRequest(APIGatewayProxyRequestEvent event) {
    var user = requestContextFactory.createCtx(event).user();
    var tripId = Objects.requireNonNull(event.getPathParameters().get("trip_id"));

    var key =
        Key.builder()
            .partitionValue(PackingListItem.formatPk(user))
            .sortValue(PackingListItem.formatSk(tripId))
            .build();

    var packingListItem = packingListTable.getItem(key);

    if (packingListItem == null) {
      return httpResponseFactory.notFound(new ErrorResponse("Not Found"));
    }

    packingListTable.deleteItem(key);

    return httpResponseFactory.noContent();
  }
}
