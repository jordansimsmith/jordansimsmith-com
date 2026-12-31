package com.jordansimsmith.tcginventory.orders.server;

import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindOffersRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.Offer;
import com.jordansimsmith.tcginventory.inventory.client.InventoryService;
import com.jordansimsmith.tcginventory.inventory.client.ReleaseUnitRequest;
import com.jordansimsmith.tcginventory.inventory.client.ReserveUnitRequest;
import com.jordansimsmith.tcginventory.listings.client.FindListingsRequest;
import com.jordansimsmith.tcginventory.listings.client.ListingService;
import com.jordansimsmith.tcginventory.orders.client.UpdateOrdersRequest;
import com.jordansimsmith.tcginventory.orders.client.UpdateOrdersResponse;
import com.jordansimsmith.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UpdateOrdersService {
  private static final Logger LOGGER = LoggerFactory.getLogger(UpdateOrdersService.class);

  // the post-acceptance members of FetchTCG's cancelled filter; its other members (REJECTED,
  // WITHDRAWN_BY_BUYER) resolve before acceptance and never produce orders
  private static final Set<String> CANCELLED_STATUSES =
      Set.of("CANCELLED_BY_SELLER", "CANCELLED_BY_BUYER");

  private static final DateTimeFormatter ACCEPTED_AT_FORMATTER =
      new DateTimeFormatterBuilder()
          .append(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
          .optionalStart()
          .appendFraction(ChronoField.MILLI_OF_SECOND, 0, 3, true)
          .optionalEnd()
          .appendOffset("+HHmm", "Z")
          .toFormatter();

  private record AllocatedUnit(String skuId, int sequenceNumber) {}

  private record PreparedOrder(Offer offer, Instant acceptedAt, List<OrderRowItem> rows) {}

  private final ListingService listingService;
  private final OrderReadRepository orderReadRepository;
  private final OrderMutationRepository orderMutationRepository;
  private final OrderSettingsRepository orderSettingsRepository;
  private final InventoryService inventoryService;
  private final Clock clock;
  private final FetchTcgService fetchTcgService;

  public UpdateOrdersService(
      OrderReadRepository orderReadRepository,
      OrderMutationRepository orderMutationRepository,
      OrderSettingsRepository orderSettingsRepository,
      FetchTcgService fetchTcgService,
      ListingService listingService,
      InventoryService inventoryService,
      Clock clock) {
    this.orderReadRepository = orderReadRepository;
    this.orderMutationRepository = orderMutationRepository;
    this.orderSettingsRepository = orderSettingsRepository;
    this.fetchTcgService = fetchTcgService;
    this.listingService = listingService;
    this.inventoryService = inventoryService;
    this.clock = clock;
  }

  public UpdateOrdersResponse updateOrders(RequestContext ctx, UpdateOrdersRequest request)
      throws ServiceException {
    var user = ctx.user();
    var allOffers = paginateOffers(ctx);
    LOGGER.info("fetched {} offers from FetchTCG for user {}", allOffers.size(), user);

    if (!allOffers.isEmpty()) {
      var statusCounts =
          allOffers.stream().collect(Collectors.groupingBy(o -> o.status(), Collectors.counting()));
      LOGGER.info("offer statuses: {}", statusCounts);
    }

    var orderSettings = orderSettingsRepository.get(user);
    var trackOrdersAfter = orderSettings == null ? null : orderSettings.getTrackOrdersAfter();
    if (trackOrdersAfter != null) {
      LOGGER.info("track_orders_after is set to {}", trackOrdersAfter);
    }

    var offerMap =
        allOffers.stream().collect(Collectors.toMap(o -> String.valueOf(o.id()), o -> o));

    var existingOrders = orderReadRepository.findAllOrders(user);
    LOGGER.info("found {} existing orders in DynamoDB", existingOrders.size());

    var existingOrderIds =
        existingOrders.stream().map(OrderItem::getOrderId).collect(Collectors.toSet());
    var newOffers =
        allOffers.stream()
            .filter(offer -> "ACCEPTED".equals(offer.status()))
            .filter(offer -> trackOrdersAfter == null || isAfterCutoff(offer, trackOrdersAfter))
            .filter(offer -> !existingOrderIds.contains(String.valueOf(offer.id())))
            .toList();

    var listingToSkuId = buildListingToSkuMap(ctx, newOffers);
    LOGGER.info("built listing-to-sku map with {} entries", listingToSkuId.size());

    var preparedOrders = prepareOrders(user, newOffers, listingToSkuId);

    for (var order : existingOrders) {
      var offer = offerMap.get(order.getOrderId());
      if (offer == null) {
        throw new IllegalStateException("FetchTCG offer not found for order " + order.getOrderId());
      }
      updateOrderState(ctx, order, offer);
    }
    LOGGER.info("synchronized {} existing orders", existingOrders.size());

    for (var preparedOrder : preparedOrders) {
      var offer = preparedOrder.offer();
      var order =
          OrderItem.create(
              user,
              String.valueOf(offer.id()),
              "reserving",
              offer.status(),
              offer.confirmedPaymentReceived(),
              offer.deliveryMode(),
              blankToNull(offer.buyerName()),
              null,
              getPostageOption(offer),
              offer.totalOfferPrice() != null ? offer.totalOfferPrice().toPlainString() : null,
              preparedOrder.rows().size(),
              preparedOrder.acceptedAt(),
              clock.now());
      orderMutationRepository.createReservingOrder(order, preparedOrder.rows());
      updateOrderState(ctx, order, offer);
    }
    LOGGER.info("created {} new orders", preparedOrders.size());
    return new UpdateOrdersResponse();
  }

  private void updateOrderState(RequestContext ctx, OrderItem order, Offer offer)
      throws ServiceException {
    var user = ctx.user();
    var status = order.getStatus();
    if ("voiding".equals(status)) {
      releaseVoidingOrder(ctx, order);
      return;
    }
    if ("reserving".equals(status)) {
      reserveOrderUnits(ctx, order);
      orderMutationRepository.advanceOrderToAwaitingPayment(user, order.getOrderId());
      status = "awaiting_payment";
    }

    if ("awaiting_payment".equals(status)) {
      var offerStatus = offer.status();
      if (offerStatus != null && CANCELLED_STATUSES.contains(offerStatus)) {
        orderMutationRepository.startVoiding(user, order, offerStatus);
        releaseVoidingOrder(ctx, order);
      } else if (Boolean.TRUE.equals(offer.confirmedPaymentReceived())) {
        orderMutationRepository.advanceOrderToPickReady(
            user,
            order.getOrderId(),
            offerStatus,
            getDeliveryInstructions(order, offer),
            getPostageOption(offer));
      }
    }
  }

  private List<Offer> paginateOffers(RequestContext ctx) throws ServiceException {
    var allOffers = new ArrayList<Offer>();
    String continuation = null;
    do {
      var response = fetchTcgService.findOffers(ctx, new FindOffersRequest(100, continuation));
      allOffers.addAll(response.offers());
      continuation = response.nextContinuation();
    } while (continuation != null);
    return allOffers;
  }

  private boolean isAfterCutoff(Offer offer, Instant cutoff) {
    if (offer.acceptedAt() == null) {
      LOGGER.warn("offer {} has null acceptedAt, skipping (fail-closed)", offer.id());
      return false;
    }
    return getAcceptedAt(offer).isAfter(cutoff);
  }

  private Instant getAcceptedAt(Offer offer) {
    var acceptedAt = offer.acceptedAt();
    if (acceptedAt == null) {
      throw new IllegalStateException("FetchTCG offer " + offer.id() + " has no acceptedAt");
    }
    try {
      return ACCEPTED_AT_FORMATTER.parse(acceptedAt, Instant::from);
    } catch (DateTimeParseException e) {
      throw new IllegalStateException(
          "offer " + offer.id() + " has unparseable acceptedAt '" + offer.acceptedAt() + "'", e);
    }
  }

  private void releaseVoidingOrder(RequestContext ctx, OrderItem order) throws ServiceException {
    var user = ctx.user();
    for (var line : orderReadRepository.findRows(user, order)) {
      for (var sequenceNumber : line.getAllocatedSequenceNumbers()) {
        inventoryService.releaseUnit(
            ctx, new ReleaseUnitRequest(line.getSkuId(), sequenceNumber, order.getOrderId()));
      }
    }
    orderMutationRepository.finishVoiding(user, order.getOrderId());
  }

  private Map<Integer, String> buildListingToSkuMap(RequestContext ctx, List<Offer> offers)
      throws ServiceException {
    var ids = new LinkedHashSet<Integer>();
    for (var offer : offers) {
      if (offer.items() == null || offer.items().isEmpty()) {
        throw new ConflictException("Offer " + offer.id() + " has no card lines; check FetchTCG");
      }
      for (var item : offer.items()) {
        if (item.listing() == null) {
          throw new ConflictException(
              "Offer " + offer.id() + " contains a line without a listing; check FetchTCG");
        }
        ids.add(item.listing().id());
      }
    }
    var listingIds = new ArrayList<>(ids);
    var map = new HashMap<Integer, String>();
    for (int start = 0; start < listingIds.size(); start += 100) {
      var response =
          listingService.findListings(
              ctx,
              new FindListingsRequest(
                  listingIds.subList(start, Math.min(start + 100, listingIds.size()))));
      for (var listing : response.listings()) {
        map.put(listing.listingId(), listing.skuId());
      }
    }
    return map;
  }

  private List<PreparedOrder> prepareOrders(
      String user, List<Offer> newOffers, Map<Integer, String> listingToSkuId)
      throws ServiceException {
    var preparedOrders = new ArrayList<PreparedOrder>();
    for (var offer : newOffers) {
      var acceptedAt = getAcceptedAt(offer);
      var lines = new ArrayList<OrderRowItem>();
      for (var item : offer.items()) {
        var listingId = item.listing().id();
        var skuId = listingToSkuId.get(listingId);
        if (skuId == null) {
          throw new ConflictException(
              "Offer "
                  + offer.id()
                  + " contains listing "
                  + listingId
                  + " with no matching inventory SKU");
        }
        if (item.quantity() <= 0) {
          throw new ConflictException("Offer " + offer.id() + " contains an invalid quantity");
        }
        lines.add(
            OrderRowItem.create(
                user,
                String.valueOf(offer.id()),
                lines.size(),
                skuId,
                listingId,
                item.quantity(),
                item.price() != null ? item.price().toPlainString() : null,
                item.listing().listedPrice() != null
                    ? item.listing().listedPrice().toPlainString()
                    : null,
                new ArrayList<>()));
      }
      preparedOrders.add(new PreparedOrder(offer, acceptedAt, List.copyOf(lines)));
    }
    return List.copyOf(preparedOrders);
  }

  private void reserveOrderUnits(RequestContext ctx, OrderItem order) throws ServiceException {
    var user = ctx.user();
    if (!"reserving".equals(order.getStatus())) {
      throw new IllegalStateException("order is not reserving");
    }
    var rows = orderReadRepository.findRows(user, order);
    var allocated = allocatedUnits(rows);
    if (allocated.size() != new HashSet<>(allocated).size()) {
      throw new IllegalStateException("order allocation contains a duplicate unit");
    }
    for (var line : rows) {
      for (int unitIndex = line.getAllocatedSequenceNumbers().size();
          unitIndex < line.getQuantity();
          unitIndex++) {
        var operationId =
            "order:" + order.getOrderId() + ":line:" + line.getPosition() + ":unit:" + unitIndex;
        var result =
            inventoryService.reserveUnit(
                ctx, new ReserveUnitRequest(operationId, order.getOrderId(), line.getSkuId()));
        orderMutationRepository.recordReservation(
            user, order.getOrderId(), line.getPosition(), unitIndex, result.sequenceNumber());
        line.getAllocatedSequenceNumbers().add(result.sequenceNumber());
      }
    }
  }

  private List<AllocatedUnit> allocatedUnits(List<OrderRowItem> rows) {
    var result = new ArrayList<AllocatedUnit>();
    for (var line : rows) {
      for (var sequenceNumber : line.getAllocatedSequenceNumbers()) {
        result.add(new AllocatedUnit(line.getSkuId(), sequenceNumber));
      }
    }
    return result;
  }

  @Nullable
  private static String getDeliveryInstructions(OrderItem order, Offer offer) {
    if (!"DELIVERY".equals(order.getDeliveryMode())) {
      return null;
    }
    var deliveryInstructions = offer.deliveryInstructions();
    if (deliveryInstructions == null || deliveryInstructions.isBlank()) {
      throw new IllegalStateException(
          "Missing FetchTCG delivery instructions for order " + offer.id());
    }
    return deliveryInstructions;
  }

  @Nullable
  private static String getPostageOption(Offer offer) {
    return offer.shippingOption() == null ? null : blankToNull(offer.shippingOption().title());
  }

  @Nullable
  private static String blankToNull(@Nullable String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
