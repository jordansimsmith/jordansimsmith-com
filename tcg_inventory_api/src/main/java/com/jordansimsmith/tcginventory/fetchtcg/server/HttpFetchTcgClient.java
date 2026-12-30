package com.jordansimsmith.tcginventory.fetchtcg.server;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateListingRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateListingResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferReviewRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingRequest;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HttpFetchTcgClient {
  private static final Logger LOGGER = LoggerFactory.getLogger(HttpFetchTcgClient.class);
  private static final String USER_AGENT =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
          + " (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
  private static final int MAX_READ_RETRIES = 3;
  private static final String SELLER_OFFER_PATH = "/v1/private/market/offers/seller/";

  private final URI baseUri;
  private final HttpClient httpClient;
  private final ObjectMapper objectMapper;
  private final Runnable pacer;

  public HttpFetchTcgClient(
      URI baseUri, HttpClient httpClient, ObjectMapper objectMapper, Runnable pacer) {
    this.baseUri = baseUri;
    this.httpClient = httpClient;
    this.objectMapper = objectMapper;
    this.pacer = pacer;
  }

  public GetProfileResponse getProfile(String bearerToken) throws ServiceException {
    var request =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v1/private/profile"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .GET()
            .build();

    var body = sendRequest(request, "profile lookup", MAX_READ_RETRIES);
    GetProfileResponse response;
    try {
      response = objectMapper.readValue(body, GetProfileResponse.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned a malformed profile response");
    }

    if (response == null || response.username() == null || response.username().isBlank()) {
      throw new IllegalStateException("FetchTCG profile did not include a username");
    }

    return response;
  }

  public GetCardResponse getCard(String cardId) throws ServiceException {
    var encodedCardId = encodePathSegment(cardId);
    var request =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v3/cards/" + encodedCardId))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .GET()
            .build();
    var body = sendRequest(request, "card lookup", MAX_READ_RETRIES);

    ProviderCardResponse response;
    try {
      response = objectMapper.readValue(body, ProviderCardResponse.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned a malformed card response");
    }
    if (response == null || !cardId.equals(response.id())) {
      throw new IllegalStateException("FetchTCG card response did not match the requested card");
    }

    var nzPricing = response.pricingData() != null ? response.pricingData().get("NZ") : null;
    var marketPrice = nzPricing != null ? nzPricing.tcgMarketPrice() : null;
    return new GetCardResponse(
        response.id(), response.name(), marketPrice, response.externalReferences());
  }

  public CatalogCardsPage findCatalogCards(String gameId, int limit, int pageOffset)
      throws ServiceException {
    try {
      return doFindCatalogCards(gameId, limit, pageOffset);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned malformed catalog search results");
    }
  }

  public ListingsPage findCardListings(String cardId, int limit, int pageOffset)
      throws ServiceException {
    var encodedCardId = encodePathSegment(cardId);
    var request =
        HttpRequest.newBuilder()
            .uri(
                baseUri.resolve(
                    "/v3/cards/"
                        + encodedCardId
                        + "/listings?countryCode=NZ&currencyCode=NZD&pageSize="
                        + limit
                        + "&pageOffset="
                        + pageOffset
                        + "&sort=PRICE_ASC"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .GET()
            .build();
    var body = sendRequest(request, "card listings lookup", MAX_READ_RETRIES);

    ProviderListingsWrapper response;
    try {
      response = objectMapper.readValue(body, ProviderListingsWrapper.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned malformed card listings");
    }
    if (response == null || response.searchResults() == null) {
      throw new IllegalStateException("FetchTCG listings response did not include a page");
    }

    var page = response.searchResults();
    if (page.content() != null) {
      for (var listing : page.content()) {
        if (listing.id() == null
            || listing.condition() == null
            || listing.listedPriceInRequestedCurrency() == null
            || listing.sellerProfileName() == null) {
          throw new IllegalStateException(
              "FetchTCG listings response contained an invalid listing");
        }
      }
    }
    return new ListingsPage(page.number(), page.size(), page.last(), page.content());
  }

  public OffersPage findOffers(String bearerToken, int limit, int page) throws ServiceException {
    var request =
        HttpRequest.newBuilder()
            .uri(
                baseUri.resolve(
                    "/v2/private/market/offers/seller?sort=NEWEST&size=" + limit + "&page=" + page))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .GET()
            .build();
    var body = sendRequest(request, "seller offers lookup", MAX_READ_RETRIES);

    ProviderOffersPage response;
    try {
      response = objectMapper.readValue(body, ProviderOffersPage.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned malformed seller offers");
    }
    if (response == null) {
      throw new IllegalStateException("FetchTCG seller offers response did not include a page");
    }
    return new OffersPage(response.number(), response.size(), response.last(), response.content());
  }

  public GetOfferResponse getSellerOffer(String bearerToken, long offerId) throws ServiceException {
    var request =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve(SELLER_OFFER_PATH + offerId))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .GET()
            .build();
    var body = sendRequest(request, "seller offer lookup", MAX_READ_RETRIES);
    ProviderSellerOffer response;
    try {
      response = objectMapper.readValue(body, ProviderSellerOffer.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned a malformed seller offer response");
    }
    if (response == null || response.id() == null || response.id() != offerId) {
      throw new IllegalStateException(
          "FetchTCG seller offer response did not match the requested offer");
    }

    var currentAction = response.currentAction();
    var trackingEligible =
        currentAction == null ? null : "SEND_TRACKING_CODE".equals(currentAction);
    var fulfillments =
        response.fulfillments() == null
            ? null
            : response.fulfillments().stream()
                .map(fulfillment -> new GetOfferResponse.Fulfillment(fulfillment.trackingNumber()))
                .toList();
    return new GetOfferResponse(
        response.id(),
        trackingEligible,
        response.trackingDetailsSent(),
        response.shippingTrackingNumber(),
        fulfillments,
        response.reviewEligible(),
        response.leftReview());
  }

  public void updateSellerOfferTracking(String bearerToken, UpdateOfferTrackingRequest request)
      throws ServiceException {
    var carrier =
        switch (request.trackingCarrier()) {
          case NZ_POST -> "NZ Post";
          case OTHER -> "Other";
        };
    var requestBody =
        Map.of("trackingCarrier", carrier, "trackingNumber", request.trackingNumber());
    String payload;
    try {
      payload = objectMapper.writeValueAsString(requestBody);
    } catch (IOException e) {
      throw new IllegalStateException(
          "FetchTCG seller offer tracking update request could not be serialized");
    }
    var httpRequest =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve(SELLER_OFFER_PATH + request.offerId() + "/shipping"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build();
    sendRequest(httpRequest, "seller offer tracking update", 0);
  }

  public void createBuyerReview(String bearerToken, UpdateOfferReviewRequest request)
      throws ServiceException {
    var requestBody = Map.of("offerId", request.offerId(), "overallRating", request.rating());
    String payload;
    try {
      payload = objectMapper.writeValueAsString(requestBody);
    } catch (IOException e) {
      throw new IllegalStateException(
          "FetchTCG buyer review creation request could not be serialized");
    }
    var httpRequest =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve(SELLER_OFFER_PATH + request.offerId() + "/leave-review"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build();
    sendRequest(httpRequest, "buyer review creation", 0);
  }

  public UpdateListingResponse updateListing(String bearerToken, UpdateListingRequest request)
      throws ServiceException {
    var requestBody = new LinkedHashMap<String, Object>();
    requestBody.put("cardId", request.cardId());
    requestBody.put("condition", request.condition());
    requestBody.put("listedPrice", request.price());
    requestBody.put("listedCurrency", "NZD");
    requestBody.put("matchPriceEnabled", false);
    requestBody.put("quantity", request.quantity());
    requestBody.put("details", "");
    if (request.frontImage() != null) {
      requestBody.put("frontImage", request.frontImage());
    }
    if (request.additionalImages() != null) {
      requestBody.put(
          "additionalImages",
          request.additionalImages().stream()
              .map(url -> new ProviderAdditionalImage(null, url))
              .toList());
    }

    String payload;
    try {
      payload = objectMapper.writeValueAsString(requestBody);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG listing update request could not be serialized");
    }
    var httpRequest =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v2/private/manage-listings"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + bearerToken)
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build();
    var body = sendRequest(httpRequest, "listing update", 0);

    ProviderUpdateListingResponse response;
    try {
      response = objectMapper.readValue(body, ProviderUpdateListingResponse.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned a malformed listing update response");
    }
    if (response == null || response.listingId() == null || response.remainingQuantity() == null) {
      throw new IllegalStateException("FetchTCG listing update response was incomplete");
    }
    return new UpdateListingResponse(response.listingId(), response.remainingQuantity());
  }

  public void deleteListing(String bearerToken, int listingId) throws ServiceException {
    var request =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v1/manage-listings/" + listingId))
            .header("User-Agent", USER_AGENT)
            .header("Authorization", "Bearer " + bearerToken)
            .DELETE()
            .build();
    try {
      sendRequest(request, "listing deletion", 0);
    } catch (NotFoundException e) {
      // deletion is complete when the listing is already absent
    }
  }

  public String createListingImage(String bearerToken, byte[] imageBytes, String filename)
      throws ServiceException {
    var boundary = UUID.randomUUID().toString();
    var request =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v2/private/manage-listings/uploadListingImage"))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .header("Authorization", "Bearer " + bearerToken)
            .POST(
                HttpRequest.BodyPublishers.ofByteArray(
                    encodeMultipart(imageBytes, filename, boundary)))
            .build();
    var body = sendRequest(request, "image upload", 0);

    ProviderImageUploadResponse response;
    try {
      response = objectMapper.readValue(body, ProviderImageUploadResponse.class);
    } catch (IOException e) {
      throw new IllegalStateException("FetchTCG returned a malformed image upload response");
    }
    if (response == null || response.imageUrl() == null || response.imageUrl().isBlank()) {
      throw new IllegalStateException(
          "FetchTCG image upload response did not include an image URL");
    }
    return response.imageUrl();
  }

  private static byte[] encodeMultipart(byte[] fileBytes, String filename, String boundary) {
    var header =
        "--"
            + boundary
            + "\r\n"
            + "Content-Disposition: form-data; name=\"file\"; filename=\""
            + filename
            + "\"\r\n"
            + "Content-Type: image/jpeg\r\n"
            + "\r\n";
    var footer = "\r\n--" + boundary + "--\r\n";
    var headerBytes = header.getBytes(StandardCharsets.UTF_8);
    var footerBytes = footer.getBytes(StandardCharsets.UTF_8);
    var body = new byte[headerBytes.length + fileBytes.length + footerBytes.length];
    System.arraycopy(headerBytes, 0, body, 0, headerBytes.length);
    System.arraycopy(fileBytes, 0, body, headerBytes.length, fileBytes.length);
    System.arraycopy(
        footerBytes, 0, body, headerBytes.length + fileBytes.length, footerBytes.length);
    return body;
  }

  private String sendRequest(HttpRequest request, String operation, int maxRetries)
      throws ServiceException {
    for (var attempt = 0; attempt <= maxRetries; attempt++) {
      pacer.run();
      if (Thread.currentThread().isInterrupted()) {
        throw new ServiceUnavailableException("FetchTCG " + operation + " was interrupted");
      }

      HttpResponse<String> response;
      try {
        response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new ServiceUnavailableException("FetchTCG " + operation + " was interrupted");
      } catch (IOException e) {
        LOGGER.warn(
            "FetchTCG request failed operation={} method={} uri={} attempt={}",
            operation,
            request.method(),
            request.uri(),
            attempt + 1,
            e);
        throw new ServiceUnavailableException(
            "FetchTCG " + operation + " is temporarily unavailable");
      }

      var statusCode = response.statusCode();
      if (statusCode >= 200 && statusCode < 300) {
        return response.body();
      }
      LOGGER.warn(
          "FetchTCG request unsuccessful operation={} method={} uri={} attempt={}"
              + " status_code={} response_body={}",
          operation,
          request.method(),
          request.uri(),
          attempt + 1,
          statusCode,
          response.body());
      if (statusCode >= 500 && attempt < maxRetries) {
        continue;
      }
      if (statusCode == 401 || statusCode == 403) {
        throw new FetchTcgAuthenticationException(statusCode);
      }
      if (statusCode == 404) {
        throw new NotFoundException("FetchTCG " + operation + " returned 404");
      }
      throw new ServiceUnavailableException(
          "FetchTCG " + operation + " is temporarily unavailable");
    }

    throw new ServiceUnavailableException("FetchTCG " + operation + " is temporarily unavailable");
  }

  private CatalogCardsPage doFindCatalogCards(String gameId, int limit, int pageOffset)
      throws IOException, ServiceException {
    var request = createCatalogRequest(gameId, limit, pageOffset);
    var body = sendRequest(request, "catalog search", MAX_READ_RETRIES);
    return objectMapper.readValue(body, ProviderCatalogCardsWrapper.class).searchResults();
  }

  private HttpRequest createCatalogRequest(String gameId, int limit, int pageOffset)
      throws IOException {
    var body = Map.of("gameIds", List.of(gameId), "pageSize", limit, "pageOffset", pageOffset);
    return HttpRequest.newBuilder(baseUri.resolve("/v1/advanced-search?currencyCode=NZD"))
        .timeout(Duration.ofSeconds(30))
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")
        .header("User-Agent", USER_AGENT)
        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
        .build();
  }

  private static String encodePathSegment(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }

  public record GetCardResponse(
      String id, String name, BigDecimal marketPrice, Map<String, String> externalReferences) {}

  public record ListingsPage(
      Integer number, Integer size, Boolean last, List<ProviderCardListing> content) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record CatalogCardsPage(
      @JsonProperty("number") int number,
      @JsonProperty("size") int size,
      @JsonProperty("totalPages") int totalPages,
      @JsonProperty("totalElements") int totalElements,
      @JsonProperty("last") boolean last,
      @JsonProperty("content") List<ProviderCatalogCard> content) {}

  public record OffersPage(
      Integer number, Integer size, Boolean last, List<ProviderOffer> content) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderSellerOffer(
      @JsonProperty("id") @Nullable Long id,
      @JsonProperty("currentAction") @Nullable String currentAction,
      @JsonProperty("trackingDetailsSent") @Nullable Boolean trackingDetailsSent,
      @JsonProperty("shippingTrackingNumber") @Nullable String shippingTrackingNumber,
      @JsonProperty("fulfillments") @Nullable List<ProviderFulfillment> fulfillments,
      @JsonProperty("reviewEligible") @Nullable Boolean reviewEligible,
      @JsonProperty("leftReview") @Nullable Boolean leftReview) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderFulfillment(
      @JsonProperty("trackingNumber") @Nullable String trackingNumber) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderAdditionalImage(
      @JsonProperty("label") @Nullable String label, @JsonProperty("url") String url) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderUpdateListingResponse(
      @JsonProperty("listingId") @Nullable Integer listingId,
      @JsonProperty("remainingQuantity") @Nullable Integer remainingQuantity) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderImageUploadResponse(@JsonProperty("imageUrl") String imageUrl) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderCardResponse(
      @JsonProperty("id") String id,
      @JsonProperty("name") String name,
      @JsonProperty("pricingData") @Nullable Map<String, ProviderPricingData> pricingData,
      @JsonProperty("externalReferences") @Nullable Map<String, String> externalReferences) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderPricingData(@JsonProperty("tcgMarketPrice") BigDecimal tcgMarketPrice) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderListingsWrapper(
      @JsonProperty("searchResults") @Nullable ProviderListingsPage searchResults) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderListingsPage(
      @JsonProperty("number") @Nullable Integer number,
      @JsonProperty("size") @Nullable Integer size,
      @JsonProperty("last") @Nullable Boolean last,
      @JsonProperty("content") @Nullable List<ProviderCardListing> content) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCardListing(
      @JsonProperty("id") @Nullable Integer id,
      @JsonProperty("condition") @Nullable String condition,
      @JsonProperty("listedPriceInRequestedCurrency")
          @Nullable BigDecimal listedPriceInRequestedCurrency,
      @JsonProperty("sellerProfileName") @Nullable String sellerProfileName,
      @JsonProperty("details") @Nullable String details) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderOffer(
      @JsonProperty("id") @Nullable Long id,
      @JsonProperty("status") @Nullable String status,
      @JsonProperty("confirmedPaymentReceived") @Nullable Boolean confirmedPaymentReceived,
      @JsonProperty("acceptedAt") @Nullable String acceptedAt,
      @JsonProperty("deliveryMode") @Nullable String deliveryMode,
      @JsonProperty("buyerName") @Nullable String buyerName,
      @JsonProperty("deliveryInstructions") @Nullable String deliveryInstructions,
      @JsonProperty("shippingOption") @Nullable ProviderShippingOption shippingOption,
      @JsonProperty("totalOfferPrice") @Nullable BigDecimal totalOfferPrice,
      @JsonProperty("items") @Nullable List<ProviderOfferItem> items) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderShippingOption(@JsonProperty("title") @Nullable String title) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderOfferItem(
      @JsonProperty("listing") @Nullable ProviderOfferListing listing,
      @JsonProperty("quantity") int quantity,
      @JsonProperty("price") @Nullable BigDecimal price) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderOfferListing(
      @JsonProperty("id") @Nullable Integer id,
      @JsonProperty("condition") @Nullable String condition,
      @JsonProperty("listedPrice") @Nullable BigDecimal listedPrice) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderOffersPage(
      @JsonProperty("number") @Nullable Integer number,
      @JsonProperty("size") @Nullable Integer size,
      @JsonProperty("last") @Nullable Boolean last,
      @JsonProperty("content") @Nullable List<ProviderOffer> content) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record GetProfileResponse(@JsonProperty("username") String username) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ProviderCatalogCardsWrapper(
      @JsonProperty("searchResults") CatalogCardsPage searchResults) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCatalogCard(
      @JsonProperty("id") String id,
      @JsonProperty("name") String name,
      @JsonProperty("game") ProviderCatalogGame game,
      @JsonProperty("set") ProviderCatalogSet set,
      @JsonProperty("cardCode") String cardCode,
      @JsonProperty("printFinish") ProviderCatalogFinish printFinish,
      @JsonProperty("printVersion") @Nullable ProviderCatalogPrintVersion printVersion,
      @JsonProperty("frontImageSmallUrl") @Nullable String frontImageSmallUrl,
      @JsonProperty("frontImageLargeUrl") @Nullable String frontImageLargeUrl,
      @JsonProperty("backImageSmallUrl") @Nullable String backImageSmallUrl,
      @JsonProperty("backImageLargeUrl") @Nullable String backImageLargeUrl,
      @JsonProperty("externalReferences") @Nullable Map<String, String> externalReferences,
      @JsonProperty("cardGroupId") @Nullable Integer cardGroupId) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCatalogGame(@JsonProperty("id") String id) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCatalogSet(
      @JsonProperty("id") String id,
      @JsonProperty("setCode") @Nullable String setCode,
      @JsonProperty("displayName") String displayName) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCatalogFinish(@JsonProperty("name") String name) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ProviderCatalogPrintVersion(
      @JsonProperty("code") String code, @JsonProperty("name") @Nullable String name) {}
}
