package com.jordansimsmith.tcginventory.orders.server;

import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.TrackingCarrier;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingRequest;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public class FulfillOrderMessageHandler {
  private final OrderReadRepository orderReadRepository;
  private final OrderMutationRepository orderMutationRepository;
  private final FetchTcgService fetchTcgService;

  public FulfillOrderMessageHandler(
      OrderReadRepository orderReadRepository,
      OrderMutationRepository orderMutationRepository,
      FetchTcgService fetchTcgService) {
    this.orderReadRepository = orderReadRepository;
    this.orderMutationRepository = orderMutationRepository;
    this.fetchTcgService = fetchTcgService;
  }

  public void handleMessage(RequestContext ctx, OrderMessage message) throws ServiceException {
    var order = orderReadRepository.getOrder(ctx.user(), message.orderId());
    if (order == null) {
      throw new IllegalStateException("fulfillment order not found");
    }
    if ("fulfilled".equals(order.getStatus())) {
      return;
    }
    if (!"fulfilling".equals(order.getStatus())) {
      throw new IllegalStateException("order is not fulfilling");
    }

    switch (order.getDeliveryMode()) {
      case "DELIVERY" -> sendTracking(ctx, order);
      case "PICKUP" -> {}
      default ->
          throw new IllegalStateException("unexpected delivery mode: " + order.getDeliveryMode());
    }
    orderMutationRepository.finishFulfilling(ctx.user(), order.getOrderId());
  }

  private void sendTracking(RequestContext ctx, OrderItem order) throws ServiceException {
    var trackingNumber =
        Objects.requireNonNull(order.getTrackingNumber(), "missing saved tracking number");
    var offerId = Long.parseLong(order.getOrderId());
    var offer = fetchTcgService.getOffer(ctx, new GetOfferRequest(offerId));
    var trackingNumbers =
        Stream.concat(
                Stream.of(offer.trackingNumber()),
                Stream.ofNullable(offer.fulfillments())
                    .flatMap(List::stream)
                    .map(GetOfferResponse.Fulfillment::trackingNumber))
            .filter(Objects::nonNull)
            .filter(number -> !number.isBlank())
            .distinct()
            .toList();
    if (!trackingNumbers.isEmpty()) {
      if (!trackingNumbers.equals(List.of(trackingNumber))) {
        throw new ConflictException("FetchTCG tracking does not match the saved tracking number");
      }
      return;
    }
    if (Boolean.TRUE.equals(offer.trackingSent())) {
      throw new ConflictException(
          "FetchTCG has sent tracking without a verifiable tracking number");
    }
    if (!Boolean.TRUE.equals(offer.trackingEligible())) {
      throw new ConflictException("FetchTCG offer cannot accept tracking");
    }

    fetchTcgService.updateOfferTracking(
        ctx, new UpdateOfferTrackingRequest(offerId, TrackingCarrier.NZ_POST, trackingNumber));
  }
}
