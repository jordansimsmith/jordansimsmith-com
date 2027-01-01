package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferReviewRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferReviewResponse;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class UpdateOfferReviewService {
  private static final String RECONNECT_MESSAGE =
      "Save or re-save your FetchTCG refresh token in settings to verify your seller account.";

  private final FetchTcgTokenProvider tokenProvider;
  private final HttpFetchTcgClient fetchTcgClient;

  public UpdateOfferReviewService(
      FetchTcgTokenProvider tokenProvider, HttpFetchTcgClient fetchTcgClient) {
    this.tokenProvider = tokenProvider;
    this.fetchTcgClient = fetchTcgClient;
  }

  public UpdateOfferReviewResponse updateOfferReview(
      RequestContext ctx, UpdateOfferReviewRequest request) throws ServiceException {
    if (request.rating() < 1 || request.rating() > 5) {
      throw new BadRequestException("rating must be between 1 and 5");
    }
    var bearerToken = tokenProvider.getBearer(ctx.user());
    try {
      fetchTcgClient.createBuyerReview(bearerToken, request);
      return new UpdateOfferReviewResponse();
    } catch (FetchTcgAuthenticationException e) {
      throw new ConflictException(RECONNECT_MESSAGE);
    }
  }
}
