package com.jordansimsmith.tcginventory.orders.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jordansimsmith.dynamodb.DynamoDbContainer;
import com.jordansimsmith.dynamodb.DynamoDbUtils;
import com.jordansimsmith.queue.FakeQueueClient;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.TcgInventoryTestFactory;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.TrackingCarrier;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferReviewRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingRequest;
import com.jordansimsmith.tcginventory.orders.client.ConfirmOrderRequest;
import com.jordansimsmith.tcginventory.orders.client.FulfillOrderRequest;
import com.jordansimsmith.tcginventory.orders.client.FulfillOrderResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Testcontainers
class FulfillOrderServiceIntegrationTest {
  private static final String TABLE_NAME = "tcg_inventory";
  private static final String USER = "seller";
  private static final String ORDER_ID = "5000000001";
  private static final long OFFER_ID = 5_000_000_001L;
  private static final String TRACKING_NUMBER = "000NzTrack";
  private static final RequestContext CONTEXT = new RequestContext(USER);
  private static final OrderMessage MESSAGE =
      new OrderMessage(USER, ORDER_ID, OrderMessageType.FULFILL);
  private static final String DEDUPLICATION_ID = ORDER_ID + ":fulfill";
  private static final Instant NOW = Instant.ofEpochSecond(1_700_000_000);

  @Container private static final DynamoDbContainer dynamoDbContainer = new DynamoDbContainer();

  private TcgInventoryTestFactory factory;
  private DynamoDbTable<OrderItem> orderTable;
  private OrderReadRepository readRepository;
  private OrderMutationRepository mutationRepository;

  @BeforeAll
  static void createTable() {
    var factory =
        TcgInventoryTestFactory.create(
            dynamoDbContainer.getEndpoint(), TcgInventoryTestFactory.UNUSED_S3_ENDPOINT);
    DynamoDbUtils.createTable(factory.dynamoDbClient(), factory.tableDefinition());
  }

  @BeforeEach
  void setUp() {
    factory =
        TcgInventoryTestFactory.create(
            dynamoDbContainer.getEndpoint(), TcgInventoryTestFactory.UNUSED_S3_ENDPOINT);
    DynamoDbUtils.reset(factory.dynamoDbClient());
    var enhanced = factory.dynamoDbEnhancedClient();
    orderTable = enhanced.table(TABLE_NAME, TableSchema.fromBean(OrderItem.class));
    var rowTable = enhanced.table(TABLE_NAME, TableSchema.fromBean(OrderRowItem.class));
    readRepository = new OrderReadRepository(orderTable, rowTable);
    mutationRepository =
        new OrderMutationRepository(
            orderTable, rowTable, factory.dynamoDbClient(), TABLE_NAME, factory.fakeClock());
    factory.fakeClock().setTime(NOW.plusSeconds(1));
  }

  @Test
  void fulfillOrderShouldSaveAndDispatchTrackingThenCompleteWithNzPost() throws Exception {
    // arrange
    seedOrder("picked", "DELIVERY");
    factory
        .fakeFetchTcgService()
        .seedOfferDetails(
            USER, new GetOfferResponse(OFFER_ID, true, false, null, null, false, false));
    var fetchTcgService = spy(factory.fakeFetchTcgService());
    var review = new UpdateOfferReviewRequest(OFFER_ID, 5);
    doAnswer(
            invocation -> {
              assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus())
                  .isEqualTo("fulfilled");
              return invocation.callRealMethod();
            })
        .when(fetchTcgService)
        .updateOfferReview(CONTEXT, review);
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act
    var response =
        factory
            .orderService()
            .fulfillOrder(
                CONTEXT, new FulfillOrderRequest(ORDER_ID, "  " + TRACKING_NUMBER + " \t"));

    // assert
    assertThat(response).isEqualTo(new FulfillOrderResponse());
    var pending = readRepository.getOrder(USER, ORDER_ID);
    assertThat(pending.getStatus()).isEqualTo("fulfilling");
    assertThat(pending.getTrackingNumber()).isEqualTo(TRACKING_NUMBER);
    assertThat(factory.fakeOrdersQueue().getSends())
        .containsExactly(new FakeQueueClient.SentMessage<>(MESSAGE, ORDER_ID, DEDUPLICATION_ID));
    factory.orderService().confirmOrder(CONTEXT, new ConfirmOrderRequest(ORDER_ID));
    factory
        .confirmPullMessageHandler()
        .handleMessage(CONTEXT, new OrderMessage(USER, ORDER_ID, OrderMessageType.CONFIRM_PULL));

    handler.handleMessage(CONTEXT, factory.fakeOrdersQueue().getMessages().getFirst());
    handler.handleMessage(CONTEXT, MESSAGE);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilled");
    assertThat(readRepository.getOrder(USER, ORDER_ID).getTrackingNumber())
        .isEqualTo(TRACKING_NUMBER);
    verify(fetchTcgService)
        .updateOfferTracking(
            CONTEXT,
            new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.NZ_POST, TRACKING_NUMBER));
    verify(fetchTcgService).updateOfferReview(CONTEXT, review);

    assertThatThrownBy(
            () ->
                factory
                    .orderService()
                    .fulfillOrder(CONTEXT, new FulfillOrderRequest(ORDER_ID, TRACKING_NUMBER)))
        .isInstanceOf(ConflictException.class);
    assertThat(factory.fakeOrdersQueue().getSends()).hasSize(1);
  }

  @Test
  void fulfillOrderShouldReviewPickupWithoutTrackingAndRejectCompletedRepeats() throws Exception {
    // arrange
    seedOrder("fulfilled", "PICKUP");
    var request = new FulfillOrderRequest(ORDER_ID, null);
    factory
        .fakeFetchTcgService()
        .seedOfferDetails(
            USER, new GetOfferResponse(OFFER_ID, false, false, null, null, true, false));
    var fetchTcgService = spy(factory.fakeFetchTcgService());
    doAnswer(
            invocation -> {
              assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus())
                  .isEqualTo("fulfilled");
              return invocation.callRealMethod();
            })
        .when(fetchTcgService)
        .getOffer(CONTEXT, new GetOfferRequest(OFFER_ID));
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act and assert
    assertThatThrownBy(() -> factory.orderService().fulfillOrder(CONTEXT, request))
        .isInstanceOf(ConflictException.class);
    assertThat(factory.fakeOrdersQueue().getSends()).isEmpty();

    seedOrder("picked", "PICKUP");
    factory.orderService().fulfillOrder(CONTEXT, request);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilling");
    handler.handleMessage(CONTEXT, MESSAGE);
    handler.handleMessage(CONTEXT, MESSAGE);

    var fulfilled = readRepository.getOrder(USER, ORDER_ID);
    assertThat(fulfilled.getStatus()).isEqualTo("fulfilled");
    assertThat(fulfilled.getTrackingNumber()).isNull();
    assertThatThrownBy(() -> factory.orderService().fulfillOrder(CONTEXT, request))
        .isInstanceOf(ConflictException.class);
    assertThat(factory.fakeOrdersQueue().getSends())
        .containsExactly(new FakeQueueClient.SentMessage<>(MESSAGE, ORDER_ID, DEDUPLICATION_ID));
    verify(fetchTcgService, never()).updateOfferTracking(any(), any());
    verify(fetchTcgService).updateOfferReview(CONTEXT, new UpdateOfferReviewRequest(OFFER_ID, 5));
  }

  @Test
  void fulfillOrderShouldRejectInvalidInputsAndUnavailableOrders() {
    // arrange
    var service = factory.orderService();
    var trackingRequest = new FulfillOrderRequest(ORDER_ID, TRACKING_NUMBER);

    // act and assert
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, trackingRequest))
        .isInstanceOf(NotFoundException.class);
    seedOrder("to_pick", "DELIVERY");
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, trackingRequest))
        .isInstanceOf(ConflictException.class);
    seedOrder("fulfilled", "DELIVERY");
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, trackingRequest))
        .isInstanceOf(ConflictException.class);
    seedOrder("picked", "DELIVERY");
    for (var request :
        List.of(
            new FulfillOrderRequest(ORDER_ID, null),
            new FulfillOrderRequest(ORDER_ID, "  "),
            new FulfillOrderRequest(ORDER_ID, "N".repeat(256)))) {
      assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, request))
          .isInstanceOf(BadRequestException.class);
    }
    seedOrder("picked", "PICKUP");
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, trackingRequest))
        .isInstanceOf(BadRequestException.class);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("picked");
    assertThat(factory.fakeOrdersQueue().getSends()).isEmpty();
  }

  @Test
  void fulfillOrderShouldLeaveSavedRequestForManualRecoveryAfterQueueFailure() {
    // arrange
    seedOrder("picked", "DELIVERY");
    var queue = spy(new FakeQueueClient<OrderMessage>());
    var failure = SdkClientException.create("sqs unavailable");
    doThrow(failure).when(queue).send(MESSAGE, ORDER_ID, DEDUPLICATION_ID);
    var service = new FulfillOrderService(readRepository, mutationRepository, queue);
    var request = new FulfillOrderRequest(ORDER_ID, TRACKING_NUMBER);

    // act and assert
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, request)).isSameAs(failure);
    var pending = readRepository.getOrder(USER, ORDER_ID);
    assertThat(pending.getStatus()).isEqualTo("fulfilling");
    assertThat(pending.getTrackingNumber()).isEqualTo(TRACKING_NUMBER);
    assertThatThrownBy(() -> service.fulfillOrder(CONTEXT, request))
        .isInstanceOf(ConflictException.class);
    verify(queue).send(MESSAGE, ORDER_ID, DEDUPLICATION_ID);
    assertThat(queue.getSends()).isEmpty();
  }

  @Test
  void fulfillOrderShouldReturnConflictWhenAdmissionLosesRace() {
    // arrange
    seedOrder("picked", "DELIVERY");
    var mutation = spy(mutationRepository);
    doAnswer(
            invocation -> {
              mutationRepository.startFulfilling(USER, ORDER_ID, "winning-reference");
              return invocation.callRealMethod();
            })
        .when(mutation)
        .startFulfilling(USER, ORDER_ID, TRACKING_NUMBER);
    var queue = new FakeQueueClient<OrderMessage>();
    var service = new FulfillOrderService(readRepository, mutation, queue);

    // act and assert
    assertThatThrownBy(
            () -> service.fulfillOrder(CONTEXT, new FulfillOrderRequest(ORDER_ID, TRACKING_NUMBER)))
        .isInstanceOf(ConflictException.class);
    assertThat(queue.getSends()).isEmpty();
    assertThat(readRepository.getOrder(USER, ORDER_ID).getTrackingNumber())
        .isEqualTo("winning-reference");
  }

  @Test
  void handleMessageShouldReconcileLostResponseBeforeRetryingTracking() throws Exception {
    // arrange
    seedOrder("picked", "DELIVERY");
    mutationRepository.startFulfilling(USER, ORDER_ID, TRACKING_NUMBER);
    factory
        .fakeFetchTcgService()
        .seedOfferDetails(
            USER, new GetOfferResponse(OFFER_ID, true, false, null, null, null, null));
    var fetchTcgService = spy(factory.fakeFetchTcgService());
    var request =
        new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.NZ_POST, TRACKING_NUMBER);
    var failure = new ServiceUnavailableException("tracking response lost");
    doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw failure;
            })
        .when(fetchTcgService)
        .updateOfferTracking(CONTEXT, request);
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act and assert
    assertThatThrownBy(() -> handler.handleMessage(CONTEXT, MESSAGE)).isSameAs(failure);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilling");
    handler.handleMessage(CONTEXT, MESSAGE);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilled");
    verify(fetchTcgService).updateOfferTracking(CONTEXT, request);
  }

  @Test
  void handleMessageShouldRejectConflictingOrUnverifiableRemoteTracking() throws Exception {
    // arrange
    seedOrder("picked", "DELIVERY");
    mutationRepository.startFulfilling(USER, ORDER_ID, TRACKING_NUMBER);
    var fetchTcgService = mock(FetchTcgService.class);
    when(fetchTcgService.getOffer(CONTEXT, new GetOfferRequest(OFFER_ID)))
        .thenReturn(
            new GetOfferResponse(
                OFFER_ID,
                true,
                true,
                TRACKING_NUMBER,
                List.of(new GetOfferResponse.Fulfillment("different")),
                null,
                null),
            new GetOfferResponse(OFFER_ID, true, true, null, null, null, null),
            new GetOfferResponse(OFFER_ID, false, false, null, null, null, null),
            new GetOfferResponse(
                OFFER_ID,
                false,
                true,
                null,
                List.of(new GetOfferResponse.Fulfillment(TRACKING_NUMBER)),
                null,
                null));
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act and assert
    for (var message :
        List.of("does not match", "without a verifiable", "cannot accept tracking")) {
      assertThatThrownBy(() -> handler.handleMessage(CONTEXT, MESSAGE))
          .isInstanceOf(ConflictException.class)
          .hasMessageContaining(message);
      assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilling");
    }
    handler.handleMessage(CONTEXT, MESSAGE);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilled");
    verify(fetchTcgService, never()).updateOfferTracking(any(), any());
  }

  @Test
  void handleMessageShouldSkipReviewWhenFetchDoesNotConfirmItCanBeSubmitted() throws Exception {
    // arrange
    seedOrder("fulfilled", "PICKUP");
    var fetchTcgService = spy(factory.fakeFetchTcgService());
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act
    for (var offer :
        List.of(
            new GetOfferResponse(OFFER_ID, false, false, null, null, false, false),
            new GetOfferResponse(OFFER_ID, false, false, null, null, true, true),
            new GetOfferResponse(OFFER_ID, false, false, null, null, null, false),
            new GetOfferResponse(OFFER_ID, false, false, null, null, true, null))) {
      fetchTcgService.seedOfferDetails(USER, offer);
      handler.handleMessage(CONTEXT, MESSAGE);
    }

    // assert
    verify(fetchTcgService, times(4)).getOffer(CONTEXT, new GetOfferRequest(OFFER_ID));
    verify(fetchTcgService, never()).updateOfferReview(any(), any());
  }

  @Test
  void handleMessageShouldRetryFailedReviewAndSkipReviewWhenFetchRecordedIt() throws Exception {
    // arrange
    seedOrder("picked", "DELIVERY");
    mutationRepository.startFulfilling(USER, ORDER_ID, TRACKING_NUMBER);
    factory
        .fakeFetchTcgService()
        .seedOfferDetails(
            USER, new GetOfferResponse(OFFER_ID, true, false, null, null, false, false));
    var fetchTcgService = spy(factory.fakeFetchTcgService());
    var review = new UpdateOfferReviewRequest(OFFER_ID, 5);
    var failedReview = new ServiceUnavailableException("review unavailable");
    var lostResponse = new ServiceUnavailableException("review response lost");
    doThrow(failedReview)
        .doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw lostResponse;
            })
        .when(fetchTcgService)
        .updateOfferReview(CONTEXT, review);
    var handler =
        new FulfillOrderMessageHandler(readRepository, mutationRepository, fetchTcgService);

    // act and assert
    assertThatThrownBy(() -> handler.handleMessage(CONTEXT, MESSAGE)).isSameAs(failedReview);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilled");
    assertThatThrownBy(() -> handler.handleMessage(CONTEXT, MESSAGE)).isSameAs(lostResponse);
    assertThat(readRepository.getOrder(USER, ORDER_ID).getStatus()).isEqualTo("fulfilled");
    handler.handleMessage(CONTEXT, MESSAGE);

    verify(fetchTcgService)
        .updateOfferTracking(
            CONTEXT,
            new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.NZ_POST, TRACKING_NUMBER));
    verify(fetchTcgService, times(2)).updateOfferReview(CONTEXT, review);
  }

  private void seedOrder(String status, String deliveryMode) {
    orderTable.putItem(
        OrderItem.create(
            USER,
            ORDER_ID,
            status,
            "ACCEPTED",
            true,
            deliveryMode,
            "Buyer",
            null,
            null,
            "2.00",
            0,
            NOW.minusSeconds(3600),
            NOW));
  }
}
