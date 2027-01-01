package com.jordansimsmith.packinglist;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class UpdateTripHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {

  private static final Logger LOGGER = LoggerFactory.getLogger(UpdateTripHandler.class);

  @VisibleForTesting
  record UpdateTripResponse(@JsonProperty("trip") Trip trip) {}

  @VisibleForTesting
  record ErrorResponse(@JsonProperty("message") String message) {}

  private final ObjectMapper objectMapper;
  private final Clock clock;
  private final RequestContextFactory requestContextFactory;
  private final HttpResponseFactory httpResponseFactory;
  private final DynamoDbTable<PackingListItem> packingListTable;
  private final TripValidator tripValidator;

  public UpdateTripHandler() {
    this(PackingListFactory.create());
  }

  @VisibleForTesting
  UpdateTripHandler(PackingListFactory factory) {
    this.objectMapper = factory.objectMapper();
    this.clock = factory.clock();
    this.requestContextFactory = factory.requestContextFactory();
    this.httpResponseFactory = factory.httpResponseFactory();
    this.packingListTable = factory.packingListTable();
    this.tripValidator = factory.tripValidator();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, @Nullable Context context) {
    try {
      return doHandleRequest(event);
    } catch (Exception e) {
      LOGGER.error("error processing update trip request", e);
      throw new RuntimeException(e);
    }
  }

  private APIGatewayV2HTTPResponse doHandleRequest(APIGatewayProxyRequestEvent event)
      throws Exception {
    var user = requestContextFactory.createCtx(event).user();
    var pathTripId = Objects.requireNonNull(event.getPathParameters().get("trip_id"));
    var request = objectMapper.readValue(event.getBody(), UpdateTripRequest.class);

    if (!pathTripId.equals(request.tripId())) {
      return httpResponseFactory.badRequest(new ErrorResponse("trip_id mismatch"));
    }

    var key =
        Key.builder()
            .partitionValue(PackingListItem.formatPk(user))
            .sortValue(PackingListItem.formatSk(pathTripId))
            .build();

    var existingItem = packingListTable.getItem(key);

    if (existingItem == null) {
      return httpResponseFactory.notFound(new ErrorResponse("Not Found"));
    }

    var now = clock.now();
    var epochSeconds = now.getEpochSecond();

    TripValidator.ValidatedTrip validatedTrip;
    try {
      validatedTrip = tripValidator.validate(request);
    } catch (TripValidator.ValidationException e) {
      return httpResponseFactory.badRequest(
          new ErrorResponse(Objects.requireNonNull(e.getMessage())));
    }

    var departureDate = LocalDate.parse(validatedTrip.departureDate());
    var returnDate = LocalDate.parse(validatedTrip.returnDate());

    var tripItems =
        validatedTrip.items().stream()
            .map(
                item ->
                    TripItem.create(
                        item.name(),
                        item.category(),
                        item.quantity(),
                        item.tags() != null ? item.tags() : List.of(),
                        TripItemStatus.fromValue(item.status())))
            .toList();

    var packingListItem =
        PackingListItem.create(
            user,
            pathTripId,
            validatedTrip.name(),
            validatedTrip.destination(),
            departureDate,
            returnDate,
            tripItems,
            existingItem.getCreatedAt(),
            now);

    packingListTable.putItem(packingListItem);

    var trip =
        new Trip(
            pathTripId,
            validatedTrip.name(),
            validatedTrip.destination(),
            validatedTrip.departureDate(),
            validatedTrip.returnDate(),
            validatedTrip.items(),
            existingItem.getCreatedAt().getEpochSecond(),
            epochSeconds);

    var response = new UpdateTripResponse(trip);

    return httpResponseFactory.ok(response);
  }
}
