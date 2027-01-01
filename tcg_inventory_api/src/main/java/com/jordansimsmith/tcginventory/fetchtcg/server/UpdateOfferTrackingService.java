package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingResponse;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class UpdateOfferTrackingService {
  private static final String RECONNECT_MESSAGE =
      "Save or re-save your FetchTCG refresh token in settings to verify your seller account.";

  private final FetchTcgTokenProvider tokenProvider;
  private final HttpFetchTcgClient fetchTcgClient;

  public UpdateOfferTrackingService(
      FetchTcgTokenProvider tokenProvider, HttpFetchTcgClient fetchTcgClient) {
    this.tokenProvider = tokenProvider;
    this.fetchTcgClient = fetchTcgClient;
  }

  public UpdateOfferTrackingResponse updateOfferTracking(
      RequestContext ctx, UpdateOfferTrackingRequest request) throws ServiceException {
    if (request.trackingNumber().isBlank() || request.trackingNumber().length() > 255) {
      throw new BadRequestException("tracking_number must contain between 1 and 255 characters");
    }
    var bearerToken = tokenProvider.getBearer(ctx.user());
    try {
      fetchTcgClient.updateSellerOfferTracking(bearerToken, request);
      return new UpdateOfferTrackingResponse();
    } catch (FetchTcgAuthenticationException e) {
      throw new ConflictException(RECONNECT_MESSAGE);
    }
  }
}
