package com.jordansimsmith.tcginventory.sifts.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.Continuations;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsRequest;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsResponse;
import com.jordansimsmith.tcginventory.sifts.client.SiftSummary;
import java.util.ArrayList;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class FindSiftsService {
  private static final int DEFAULT_LIMIT = 20;
  private static final int MAX_LIMIT = 100;

  private final SiftReadRepository siftReadRepository;
  private final ObjectMapper objectMapper;

  public FindSiftsService(SiftReadRepository siftReadRepository, ObjectMapper objectMapper) {
    this.siftReadRepository = siftReadRepository;
    this.objectMapper = objectMapper;
  }

  public FindSiftsResponse findSifts(RequestContext ctx, FindSiftsRequest request)
      throws ServiceException {
    var limit = request.limit() == null ? DEFAULT_LIMIT : request.limit();
    if (limit < 1 || limit > MAX_LIMIT) {
      throw new BadRequestException("limit must be between 1 and 100");
    }

    var page =
        siftReadRepository.findSifts(ctx.user(), limit, decodeContinuation(request.continuation()));
    var summaries = new ArrayList<SiftSummary>();
    for (var item : page.items()) {
      summaries.add(
          new SiftSummary(
              item.getSiftId(),
              item.getGame(),
              item.getFilename(),
              item.getRowCount(),
              item.getPriceThreshold(),
              item.getPriceCurrency(),
              item.getCreatedAt().getEpochSecond()));
    }
    return new FindSiftsResponse(
        summaries, Continuations.encode(page.lastEvaluatedKey(), objectMapper));
  }

  @Nullable
  private Map<String, AttributeValue> decodeContinuation(@Nullable String continuation)
      throws BadRequestException {
    if (continuation == null || continuation.isEmpty()) {
      return null;
    }
    try {
      return Continuations.decode(continuation, objectMapper);
    } catch (RuntimeException e) {
      throw new BadRequestException("Invalid continuation", e);
    }
  }
}
