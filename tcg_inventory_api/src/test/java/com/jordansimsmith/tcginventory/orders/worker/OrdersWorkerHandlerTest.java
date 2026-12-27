package com.jordansimsmith.tcginventory.orders.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.TcgInventoryFactory;
import com.jordansimsmith.tcginventory.orders.server.ConfirmPullMessageHandler;
import com.jordansimsmith.tcginventory.orders.server.FulfillOrderMessageHandler;
import com.jordansimsmith.tcginventory.orders.server.OrderMessage;
import com.jordansimsmith.tcginventory.orders.server.OrderMessageType;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrdersWorkerHandlerTest {
  private static final String CONFIRM_PULL_BODY =
      "{\"user\":\"seller\",\"order_id\":\"order-123\",\"type\":\"confirm_pull\"}";

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final ConfirmPullMessageHandler messageHandler = mock(ConfirmPullMessageHandler.class);
  private final FulfillOrderMessageHandler fulfillOrderMessageHandler =
      mock(FulfillOrderMessageHandler.class);
  private OrdersWorkerHandler handler;

  @BeforeEach
  void setUp() {
    var factory = mock(TcgInventoryFactory.class);
    when(factory.objectMapper()).thenReturn(objectMapper);
    when(factory.confirmPullMessageHandler()).thenReturn(messageHandler);
    when(factory.fulfillOrderMessageHandler()).thenReturn(fulfillOrderMessageHandler);
    handler = new OrdersWorkerHandler(factory);
  }

  @Test
  void handleRequestShouldDeserializeMessageAndDelegateWithItsUser() throws Exception {
    var event = event(CONFIRM_PULL_BODY);

    var result = handler.handleRequest(event, null);

    assertThat(result).isNull();
    verify(messageHandler)
        .handleMessage(
            new RequestContext("seller"),
            new OrderMessage("seller", "order-123", OrderMessageType.CONFIRM_PULL));
  }

  @Test
  void handleRequestShouldDispatchFulfillmentToItsHandler() throws Exception {
    // arrange
    var event = event("{\"user\":\"seller\",\"order_id\":\"order-123\",\"type\":\"fulfill\"}");

    // act
    handler.handleRequest(event, null);

    // assert
    verify(fulfillOrderMessageHandler)
        .handleMessage(
            new RequestContext("seller"),
            new OrderMessage("seller", "order-123", OrderMessageType.FULFILL));
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldFailWhenTypeIsMissingOrNull() {
    // arrange
    var missingType = event("{\"user\":\"seller\",\"order_id\":\"order-123\"}");
    var nullType = event("{\"user\":\"seller\",\"order_id\":\"order-123\",\"type\":null}");

    // act and assert
    for (var event : List.of(missingType, nullType)) {
      assertThatThrownBy(() -> handler.handleRequest(event, null))
          .isInstanceOf(RuntimeException.class)
          .hasCauseInstanceOf(IllegalArgumentException.class);
    }
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldFailWhenTypeIsUnknown() {
    // arrange
    var unknownType =
        event("{\"user\":\"seller\",\"order_id\":\"order-123\",\"type\":\"unknown\"}");

    // act and assert
    assertThatThrownBy(() -> handler.handleRequest(unknownType, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(JsonProcessingException.class);
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldFailMalformedJsonBeforeDelegating() {
    var event = event("not-json");

    assertThatThrownBy(() -> handler.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(JsonProcessingException.class);
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldFailUnexpectedRecordCountBeforeDelegating() {
    var event = new SQSEvent();
    event.setRecords(List.of());

    assertThatThrownBy(() -> handler.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldFailMultipleRecordsBeforeDelegating() {
    var event = new SQSEvent();
    var firstMessage = new SQSEvent.SQSMessage();
    firstMessage.setBody("{}");
    var secondMessage = new SQSEvent.SQSMessage();
    secondMessage.setBody("{}");
    event.setRecords(List.of(firstMessage, secondMessage));

    assertThatThrownBy(() -> handler.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCauseInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(messageHandler);
  }

  @Test
  void handleRequestShouldRetainCheckedServiceFailureAsCause() throws Exception {
    var event = event(CONFIRM_PULL_BODY);
    var failure = new NotFoundException("missing order");
    doThrow(failure).when(messageHandler).handleMessage(any(), any());

    assertThatThrownBy(() -> handler.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCause(failure);
  }

  @Test
  void handleRequestShouldRetainRuntimeFailureAsCause() throws Exception {
    var event = event(CONFIRM_PULL_BODY);
    var failure = new IllegalStateException("storage failed");
    doThrow(failure).when(messageHandler).handleMessage(any(), any());

    assertThatThrownBy(() -> handler.handleRequest(event, null))
        .isInstanceOf(RuntimeException.class)
        .hasCause(failure);
  }

  private SQSEvent event(String body) {
    var message = new SQSEvent.SQSMessage();
    message.setBody(body);
    var event = new SQSEvent();
    event.setRecords(List.of(message));
    return event;
  }
}
