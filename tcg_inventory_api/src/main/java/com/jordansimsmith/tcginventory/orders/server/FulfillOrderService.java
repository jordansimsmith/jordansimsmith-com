package com.jordansimsmith.tcginventory.orders.server;

import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.orders.client.FulfillOrderRequest;
import com.jordansimsmith.tcginventory.orders.client.FulfillOrderResponse;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

public class FulfillOrderService {
  private final OrderReadRepository orderReadRepository;
  private final OrderMutationRepository orderMutationRepository;
  private final QueueClient<OrderMessage> ordersQueue;

  public FulfillOrderService(
      OrderReadRepository orderReadRepository,
      OrderMutationRepository orderMutationRepository,
      QueueClient<OrderMessage> ordersQueue) {
    this.orderReadRepository = orderReadRepository;
    this.orderMutationRepository = orderMutationRepository;
    this.ordersQueue = ordersQueue;
  }

  public FulfillOrderResponse fulfillOrder(RequestContext ctx, FulfillOrderRequest request)
      throws ServiceException {
    var orderId = request.orderId();
    if (orderId == null || orderId.isBlank()) {
      throw new BadRequestException("order_id is required");
    }

    var order = loadOrder(ctx, orderId);
    if (!"picked".equals(order.getStatus())) {
      throw new ConflictException("order is not ready to fulfill");
    }

    var trackingNumber = validateTrackingNumber(order.getDeliveryMode(), request.trackingNumber());
    try {
      orderMutationRepository.startFulfilling(ctx.user(), orderId, trackingNumber);
    } catch (ConditionalCheckFailedException e) {
      throw new ConflictException("order is not ready to fulfill", e);
    }
    ordersQueue.send(
        new OrderMessage(ctx.user(), orderId, OrderMessageType.FULFILL),
        orderId,
        orderId + ":fulfill");
    return new FulfillOrderResponse();
  }

  private OrderItem loadOrder(RequestContext ctx, String orderId) throws NotFoundException {
    var order = orderReadRepository.getOrder(ctx.user(), orderId);
    if (order == null) {
      throw new NotFoundException("Not Found");
    }
    return order;
  }

  @Nullable
  private String validateTrackingNumber(String deliveryMode, @Nullable String trackingNumber)
      throws BadRequestException {
    return switch (deliveryMode) {
      case "DELIVERY" -> {
        if (trackingNumber == null) {
          throw new BadRequestException("tracking_number is required for delivery");
        }
        var normalized = trackingNumber.strip();
        if (normalized.isEmpty() || normalized.length() > 255) {
          throw new BadRequestException("tracking_number must contain 1 to 255 characters");
        }
        yield normalized;
      }
      case "PICKUP" -> {
        if (trackingNumber != null) {
          throw new BadRequestException("tracking_number is only allowed for delivery");
        }
        yield null;
      }
      default -> throw new IllegalStateException("unexpected delivery mode: " + deliveryMode);
    };
  }
}
