package com.jordansimsmith.tcginventory.catalog.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.tcginventory.catalog.server.CatalogRefreshMessage;
import com.jordansimsmith.tcginventory.catalog.server.CatalogRefreshMessageHandler;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class CatalogWorkerHandlerTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final CatalogRefreshMessageHandler catalogRefreshMessageHandler =
      mock(CatalogRefreshMessageHandler.class);
  private final CatalogWorkerHandler handler =
      new CatalogWorkerHandler(objectMapper, catalogRefreshMessageHandler);

  @Test
  void handleRequestShouldDispatchMessagesRegardlessOfSchemaVersion() throws Exception {
    // arrange
    var missingVersion = "{\"game\":\"pokemon\",\"scheduled_at\":\"2026-12-10T22:00:00Z\"}";
    var messages =
        List.of(
            new CatalogRefreshMessage("pokemon", "2026-12-10T22:00:00Z", 1),
            new CatalogRefreshMessage("pokemon", "2026-12-10T22:00:00Z", 2),
            new CatalogRefreshMessage("pokemon", "2026-12-10T22:00:00Z", 3));

    // act
    handler.handleRequest(event(missingVersion), null);
    for (var message : messages) {
      handler.handleRequest(event(objectMapper.writeValueAsString(message)), null);
    }

    // assert
    verify(catalogRefreshMessageHandler)
        .handleMessage(
            any(RequestContext.class),
            eq(new CatalogRefreshMessage("pokemon", "2026-12-10T22:00:00Z", 0)));
    for (var message : messages) {
      verify(catalogRefreshMessageHandler).handleMessage(any(RequestContext.class), eq(message));
    }
  }

  private SQSEvent event(String body) {
    var record = new SQSEvent.SQSMessage();
    record.setBody(body);
    var event = new SQSEvent();
    event.setRecords(List.of(record));
    return event;
  }
}
