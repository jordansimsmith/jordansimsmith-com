package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.jordansimsmith.service.RequestContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class FakeFetchTcgService implements FetchTcgService {
  private record OfferKey(String user, long offerId) {}

  private final Map<String, String> sellerUsernames = new HashMap<>();
  private final Map<String, GetCardResponse> cards = new HashMap<>();
  private final Map<String, List<CardListing>> listings = new HashMap<>();
  private final Map<String, List<Offer>> offers = new HashMap<>();
  private final Map<OfferKey, GetOfferResponse> offerDetails = new HashMap<>();
  private final Map<String, Integer> listingIds = new HashMap<>();
  private final Map<String, FindCatalogCardsResponse> catalogPages = new HashMap<>();
  private final List<FindCatalogCardsRequest> catalogRequests = new ArrayList<>();
  private int nextListingId = 900000;
  private int nextImageId = 1;

  @Override
  public GetAccountResponse getAccount(RequestContext ctx, GetAccountRequest request) {
    return new GetAccountResponse(sellerUsernames.getOrDefault(ctx.user(), ctx.user()), 0L);
  }

  @Override
  public UpdateCredentialsResponse updateCredentials(
      RequestContext ctx, UpdateCredentialsRequest request) {
    var username = sellerUsernames.getOrDefault(ctx.user(), ctx.user());
    return new UpdateCredentialsResponse(username, 0L);
  }

  @Override
  public GetCardResponse getCard(RequestContext ctx, GetCardRequest request) {
    return cards.getOrDefault(
        request.cardId(), new GetCardResponse(request.cardId(), "Unknown", null, Map.of()));
  }

  @Override
  public FindCatalogCardsResponse findCatalogCards(
      RequestContext ctx, FindCatalogCardsRequest request) {
    catalogRequests.add(request);
    return Objects.requireNonNull(
        catalogPages.get(request.gameId() + "#" + request.continuation()));
  }

  public void seedCatalogPage(
      String gameId, @Nullable String continuation, FindCatalogCardsResponse response) {
    catalogPages.put(gameId + "#" + continuation, response);
  }

  public List<FindCatalogCardsRequest> getCatalogRequests() {
    return List.copyOf(catalogRequests);
  }

  @Override
  public FindCardListingsResponse findCardListings(
      RequestContext ctx, FindCardListingsRequest request) {
    var page = request.continuation() == null ? 0 : Integer.parseInt(request.continuation());
    var limit = request.limit() == null ? 100 : request.limit();
    var allListings = listings.getOrDefault(request.cardId(), List.of());
    var start = page * limit;
    var end = Math.min(start + limit, allListings.size());
    var pageListings =
        start >= allListings.size() ? List.<CardListing>of() : allListings.subList(start, end);
    var nextContinuation = end < allListings.size() ? Integer.toString(page + 1) : null;
    return new FindCardListingsResponse(pageListings, nextContinuation);
  }

  @Override
  public FindOffersResponse findOffers(RequestContext ctx, FindOffersRequest request) {
    var page = request.continuation() == null ? 0 : Integer.parseInt(request.continuation());
    var limit = request.limit() == null ? 100 : request.limit();
    var allOffers = offers.getOrDefault(ctx.user(), List.of());
    var start = page * limit;
    var end = Math.min(start + limit, allOffers.size());
    var pageOffers = start >= allOffers.size() ? List.<Offer>of() : allOffers.subList(start, end);
    var nextContinuation = end < allOffers.size() ? Integer.toString(page + 1) : null;
    return new FindOffersResponse(pageOffers, nextContinuation);
  }

  @Override
  public GetOfferResponse getOffer(RequestContext ctx, GetOfferRequest request) {
    return Objects.requireNonNull(offerDetails.get(new OfferKey(ctx.user(), request.offerId())));
  }

  @Override
  public UpdateOfferTrackingResponse updateOfferTracking(
      RequestContext ctx, UpdateOfferTrackingRequest request) {
    var offer = getOffer(ctx, new GetOfferRequest(request.offerId()));
    seedOfferDetails(
        ctx.user(),
        new GetOfferResponse(
            offer.offerId(),
            false,
            true,
            request.trackingNumber(),
            List.of(new GetOfferResponse.Fulfillment(request.trackingNumber())),
            true,
            offer.reviewSubmitted()));
    return new UpdateOfferTrackingResponse();
  }

  @Override
  public UpdateOfferReviewResponse updateOfferReview(
      RequestContext ctx, UpdateOfferReviewRequest request) {
    var offer = getOffer(ctx, new GetOfferRequest(request.offerId()));
    seedOfferDetails(
        ctx.user(),
        new GetOfferResponse(
            offer.offerId(),
            false,
            offer.trackingSent(),
            offer.trackingNumber(),
            offer.fulfillments(),
            false,
            true));
    return new UpdateOfferReviewResponse();
  }

  public void seedOfferDetails(String user, GetOfferResponse offer) {
    offerDetails.put(new OfferKey(user, offer.offerId()), offer);
  }

  public void seedListingId(String user, String cardId, String condition, int listingId) {
    listingIds.put(user + "#" + cardId + "#" + condition, listingId);
  }

  @Override
  public UpdateListingResponse updateListing(RequestContext ctx, UpdateListingRequest request) {
    var listingKey = ctx.user() + "#" + request.cardId() + "#" + request.condition();
    var listingId = listingIds.computeIfAbsent(listingKey, key -> nextListingId++);
    return new UpdateListingResponse(listingId, request.quantity());
  }

  @Override
  public DeleteListingResponse deleteListing(RequestContext ctx, DeleteListingRequest request) {
    listingIds
        .entrySet()
        .removeIf(
            entry ->
                entry.getKey().startsWith(ctx.user() + "#")
                    && entry.getValue() == request.listingId());
    return new DeleteListingResponse();
  }

  @Override
  public CreateListingImageResponse createListingImage(
      RequestContext ctx, CreateListingImageRequest request) {
    return new CreateListingImageResponse(
        "https://listing-img.fetchtcg.com/fake/listing/" + nextImageId++ + ".jpg");
  }

  public void seedSellerUsername(String user, String username) {
    sellerUsernames.put(user, username);
  }

  public void seedCard(String cardId, GetCardResponse response) {
    cards.put(cardId, response);
  }

  public void seedListings(String cardId, List<CardListing> response) {
    listings.put(cardId, response);
  }

  public void seedOffers(String user, List<Offer> response) {
    offers.put(user, response);
  }

  public void reset() {
    catalogPages.clear();
    catalogRequests.clear();
    sellerUsernames.clear();
    cards.clear();
    listings.clear();
    offers.clear();
    offerDetails.clear();
    listingIds.clear();
    nextListingId = 900000;
    nextImageId = 1;
  }
}
