package com.jordansimsmith.tcginventory.fetchtcg;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public final class FetchTcgStubServer {
  private record SellerOffer(String trackingNumberJson, boolean leftReview) {}

  private static final String SELLER_OFFER_PATH = "/v1/private/market/offers/seller/99001";
  private static final AtomicInteger sellerOfferCallCount = new AtomicInteger(0);
  private static final AtomicInteger imageUploadCount = new AtomicInteger(0);
  private static final AtomicReference<SellerOffer> sellerOffer =
      new AtomicReference<>(new SellerOffer(null, false));

  private static volatile boolean listingStored;
  private static volatile String lastFrontImageJson;
  private static volatile String lastAdditionalImagesJson;
  private static volatile String lastListedPriceJson;

  private static final String CARD_RESPONSE =
      """
      {"id":"mtg_168_c_dom_normal","name":"Test Card","pricingData":{"NZ":{"tcgMarketPrice":1.50}},\
      "externalReferences":{"scryfallId":"a1b2c3d4-e5f6-7890-abcd-ef1234567890"}}\
      """;

  private static final String HIT_CARD_RESPONSE =
      """
      {"id":"mtg_hit_c_dom_normal","name":"Test Hit","pricingData":{"NZ":{"tcgMarketPrice":60.00}},\
      "externalReferences":{"scryfallId":"aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"}}\
      """;

  private static final String LISTINGS_RESPONSE =
      """
      {"searchResults":{"number":0,"size":100,"last":true,"content":[]}}\
      """;

  private static final String HIT_LISTINGS_RESPONSE =
      """
      {"searchResults":{"number":0,"size":100,"last":true,"content":[{"id":900010,"condition":"raw-nm","listedPriceInRequestedCurrency":40.00,"sellerProfileName":"jordan"},{"id":900011,"condition":"raw-nm","listedPriceInRequestedCurrency":50.00,"sellerProfileName":"rival"}]}}\
      """;

  private static final String SELLER_OFFERS_EMPTY =
      """
      {"content":[],"number":0,"size":100,"last":true,"totalPages":1}\
      """;

  private static final String PROFILE_RESPONSE = "{\"username\":\"jordan\"}";

  private static final String SELLER_OFFERS_WITH_ORDER =
      """
      {"content":[{"id":99001,"status":"ACCEPTED","confirmedPaymentReceived":true,\
      "deliveryMode":"DELIVERY","totalOfferPrice":1.50,\
      "buyerName":"Chris Andrew (generic)",\
      "deliveryInstructions":"32 Abercrombie Street\\nHowick, Auckland 2014",\
      "buyerRegionAddress":{"line1":"17 Profile Street","line2":null,"suburb":"Howick",\
      "city":"Auckland","postCode":"2014","country":"NZ","latitude":-36.892998},\
      "shippingOption":{"id":18271,"title":"Economy Tracked","total":7.50},\
      "items":[{"listing":{"id":900001,"condition":"raw-lp","listedPrice":2.00},"quantity":1,"price":1.50}]}],\
      "number":0,"size":100,"last":true,"totalPages":1}\
      """;

  private FetchTcgStubServer() {}

  public static void main(String[] args) throws Exception {
    var server = HttpServer.create(new InetSocketAddress(8080), 0);

    server.createContext(
        "/health", exchange -> respond(exchange, 200, "text/plain; charset=utf-8", "ok"));
    server.createContext("/v3/cards", exchange -> handleCards(exchange));
    server.createContext(
        "/v1/private/profile",
        exchange -> {
          if (exchange.getRequestHeaders().getFirst("Authorization") == null) {
            respond(exchange, 401, "application/json", "{}");
          } else {
            respond(exchange, 200, "application/json", PROFILE_RESPONSE);
          }
        });
    server.createContext(
        "/v2/private/market/offers/seller",
        exchange -> {
          var response =
              sellerOfferCallCount.incrementAndGet() <= 1
                  ? SELLER_OFFERS_EMPTY
                  : SELLER_OFFERS_WITH_ORDER;
          respond(exchange, 200, "application/json", response);
        });
    server.createContext(SELLER_OFFER_PATH, FetchTcgStubServer::handleSellerOffer);
    server.createContext(
        "/v2/private/manage-listings/uploadListingImage",
        exchange -> handleUploadListingImage(exchange));
    server.createContext("/v2/private/manage-listings", exchange -> handleUpsertListing(exchange));
    server.createContext("/v1/manage-listings", exchange -> handleManageListings(exchange));

    server.start();
    Thread.currentThread().join();
  }

  private static void handleSellerOffer(HttpExchange exchange) throws IOException {
    if (exchange.getRequestHeaders().getFirst("Authorization") == null) {
      respond(exchange, 401, "application/json", "{}");
      return;
    }
    var path = exchange.getRequestURI().getPath();
    var method = exchange.getRequestMethod();
    if (path.equals(SELLER_OFFER_PATH) && method.equals("GET")) {
      respond(exchange, 200, "application/json", sellerOfferJson(sellerOffer.get()));
    } else if (path.equals(SELLER_OFFER_PATH + "/shipping") && method.equals("POST")) {
      var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      var trackingNumber = extractJsonField(body, "trackingNumber");
      var carrier = extractJsonField(body, "trackingCarrier");
      if (trackingNumber == null
          || !("\"NZ Post\"".equals(carrier) || "\"Other\"".equals(carrier))) {
        respond(exchange, 400, "application/json", "{}");
        return;
      }
      var updated =
          sellerOffer.updateAndGet(offer -> new SellerOffer(trackingNumber, offer.leftReview()));
      respond(exchange, 200, "application/json", sellerOfferJson(updated));
    } else if (path.equals(SELLER_OFFER_PATH + "/leave-review") && method.equals("POST")) {
      var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      var rating = extractJsonField(body, "overallRating");
      if (!"99001".equals(extractJsonField(body, "offerId")) || rating == null) {
        respond(exchange, 400, "application/json", "{}");
        return;
      }
      sellerOffer.updateAndGet(offer -> new SellerOffer(offer.trackingNumberJson(), true));
      respond(exchange, 200, "application/json", "{\"overallRating\":" + rating + "}");
    } else {
      respond(exchange, 404, "application/json", "{}");
    }
  }

  private static String sellerOfferJson(SellerOffer offer) {
    var trackingSent = offer.trackingNumberJson() != null;
    var action =
        offer.leftReview() ? "AWAIT_REVIEW" : trackingSent ? "SEND_REVIEW" : "SEND_TRACKING_CODE";
    var fulfillments =
        trackingSent ? "[{\"trackingNumber\":" + offer.trackingNumberJson() + "}]" : "[]";
    return """
    {"id":99001,"currentAction":"%s","trackingDetailsSent":%s,"shippingTrackingNumber":%s,
     "fulfillments":%s,"reviewEligible":%s,"leftReview":%s}
    """
        .formatted(
            action,
            trackingSent,
            offer.trackingNumberJson(),
            fulfillments,
            trackingSent && !offer.leftReview(),
            offer.leftReview());
  }

  private static void handleCards(HttpExchange exchange) throws IOException {
    var query = exchange.getRequestURI().getQuery();
    var path = exchange.getRequestURI().getPath();

    if (query != null && query.contains("countryCode=")) {
      var listings =
          path.contains("/mtg_hit_c_dom_normal/") ? HIT_LISTINGS_RESPONSE : LISTINGS_RESPONSE;
      respond(exchange, 200, "application/json", listings);
    } else if (query != null && query.contains("cardName=")) {
      respond(exchange, 500, "application/json", "{}");
    } else if (path.endsWith("/mtg_hit_c_dom_normal")) {
      respond(exchange, 200, "application/json", HIT_CARD_RESPONSE);
    } else {
      respond(exchange, 200, "application/json", CARD_RESPONSE);
    }
  }

  private static void handleUploadListingImage(HttpExchange exchange) throws IOException {
    exchange.getRequestBody().readAllBytes();
    var imageUrl =
        "https://listing-img.fetchtcg.com/stub/listing/"
            + imageUploadCount.incrementAndGet()
            + ".jpg";
    respond(exchange, 200, "application/json", "{\"imageUrl\":\"" + imageUrl + "\"}");
  }

  private static void handleUpsertListing(HttpExchange exchange) throws IOException {
    var requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    lastFrontImageJson = extractJsonField(requestBody, "frontImage");
    lastAdditionalImagesJson = extractJsonField(requestBody, "additionalImages");
    lastListedPriceJson = extractJsonField(requestBody, "listedPrice");
    listingStored = true;
    respond(exchange, 200, "application/json", listingJson());
  }

  private static void handleManageListings(HttpExchange exchange) throws IOException {
    if ("DELETE".equalsIgnoreCase(exchange.getRequestMethod())) {
      respond(exchange, 200, "application/json", "");
      return;
    }
    if (!listingStored) {
      respond(exchange, 200, "application/json", "{\"content\":[]}");
      return;
    }
    respond(exchange, 200, "application/json", "{\"content\":[" + listingJson() + "]}");
  }

  private static String listingJson() {
    var listing = new StringBuilder("{\"listingId\":900001,\"remainingQuantity\":1");
    if (lastListedPriceJson != null) {
      listing.append(",\"listedPrice\":").append(lastListedPriceJson);
    }
    if (lastFrontImageJson != null) {
      listing.append(",\"frontImage\":").append(lastFrontImageJson);
    }
    if (lastAdditionalImagesJson != null) {
      listing.append(",\"additionalImages\":").append(lastAdditionalImagesJson);
    }
    return listing.append("}").toString();
  }

  private static String extractJsonField(String json, String field) {
    var matcher =
        Pattern.compile(
                "\""
                    + field
                    + "\"\\s*:\\s*(\"(?:\\\\.|[^\"\\\\])*\"|\\[[^\\]]*\\]|null|-?\\d+(?:\\.\\d+)?|true|false)")
            .matcher(json);
    return matcher.find() ? matcher.group(1) : null;
  }

  private static void respond(
      HttpExchange exchange, int statusCode, String contentType, String bodyText)
      throws IOException {
    var body = bodyText.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", contentType);
    exchange.sendResponseHeaders(statusCode, body.length);
    try (var output = exchange.getResponseBody()) {
      output.write(body);
    }
  }
}
