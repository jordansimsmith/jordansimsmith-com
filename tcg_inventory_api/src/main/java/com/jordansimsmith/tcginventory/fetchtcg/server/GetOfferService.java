package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferResponse;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class GetOfferService {
  private static final String RECONNECT_MESSAGE =
      "Save or re-save your FetchTCG refresh token in settings to verify your seller account.";

  private final FetchTcgTokenProvider tokenProvider;
  private final HttpFetchTcgClient fetchTcgClient;

  public GetOfferService(FetchTcgTokenProvider tokenProvider, HttpFetchTcgClient fetchTcgClient) {
    this.tokenProvider = tokenProvider;
    this.fetchTcgClient = fetchTcgClient;
  }

  public GetOfferResponse getOffer(RequestContext ctx, GetOfferRequest request)
      throws ServiceException {
    var bearerToken = tokenProvider.getBearer(ctx.user());
    try {
      return fetchTcgClient.getSellerOffer(bearerToken, request.offerId());
    } catch (FetchTcgAuthenticationException e) {
      throw new ConflictException(RECONNECT_MESSAGE);
    }
  }
}
