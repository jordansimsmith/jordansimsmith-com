package com.jordansimsmith.tcgaccounting.imports.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.TcgAccountingFactory;
import com.jordansimsmith.tcgaccounting.imports.server.ImportMessage;
import com.jordansimsmith.tcgaccounting.imports.server.ProcessImportMessageHandler;
import java.io.IOException;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NullMarked
public class ImportsWorkerHandler implements RequestHandler<SQSEvent, Void> {
  private static final Logger LOGGER = LoggerFactory.getLogger(ImportsWorkerHandler.class);
  private final ObjectMapper mapper;
  private final ProcessImportMessageHandler handler;

  public ImportsWorkerHandler() {
    this(TcgAccountingFactory.create());
  }

  public ImportsWorkerHandler(TcgAccountingFactory factory) {
    this(factory.objectMapper(), factory.processImportMessageHandler());
  }

  public ImportsWorkerHandler(ObjectMapper mapper, ProcessImportMessageHandler handler) {
    this.mapper = mapper;
    this.handler = handler;
  }

  @Override
  public @Nullable Void handleRequest(SQSEvent event, @Nullable Context context) {
    try {
      doHandleRequest(event);
      return null;
    } catch (Exception e) {
      LOGGER.error("imports worker invocation failed: {}", e.getClass().getSimpleName());
      throw new RuntimeException(e);
    }
  }

  private void doHandleRequest(SQSEvent event) throws IOException, ServiceException {
    if (event.getRecords().size() != 1) {
      throw new IllegalArgumentException("Expected one SQS record");
    }
    var message = mapper.readValue(event.getRecords().getFirst().getBody(), ImportMessage.class);
    LOGGER.info("processing import {}", message.importId());
    switch (message.type()) {
      case PROCESS -> handler.handleMessage(new RequestContext(message.user()), message);
    }
    LOGGER.info("import {} ready for review", message.importId());
  }
}
