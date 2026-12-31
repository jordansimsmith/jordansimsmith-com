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

  private static final String SELLER_OFFER_PATH = "/v1/private/market/offers/seller/";
  private static final AtomicInteger sellerOfferCallCount = new AtomicInteger(0);
  private static final AtomicInteger imageUploadCount = new AtomicInteger(0);
  private static final AtomicReference<SellerOffer> courierOffer =
      new AtomicReference<>(new SellerOffer(null, false));
  private static final AtomicReference<SellerOffer> pickupOffer =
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

  private static final String PROFILE_RESPONSE = "{\"username\":\"jordan\"}";

  private static final String COURIER_OFFER =
      """
      {"id":99001,"status":"ACCEPTED","confirmedPaymentReceived":true,\
      "acceptedAt":"2026-08-11T04:42:12.476+0000",\
      "deliveryMode":"DELIVERY","totalOfferPrice":1.50,\
      "buyerName":"Chris Andrew (generic)",\
      "deliveryInstructions":"32 Abercrombie Street\\nHowick, Auckland 2014",\
      "buyerRegionAddress":{"line1":"17 Profile Street","line2":null,"suburb":"Howick",\
      "city":"Auckland","postCode":"2014","country":"NZ","latitude":-36.892998},\
      "shippingOption":{"id":18271,"title":"Economy Tracked","total":7.50},\
      "items":[{"listing":{"id":900001,"condition":"raw-lp","listedPrice":2.00},"quantity":1,"price":1.50}]}\
      """;

  private static final String PICKUP_OFFER =
      """
      {"id":99002,"status":"ACCEPTED","confirmedPaymentReceived":true,\
      "acceptedAt":"2026-08-11T04:43:12.476+0000",\
      "deliveryMode":"PICKUP","totalOfferPrice":2.00,"buyerName":"Pickup buyer",\
      "items":[{"listing":{"id":900001,"condition":"raw-lp","listedPrice":2.00},"quantity":1,"price":2.00}]}\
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
          var offers =
              switch (sellerOfferCallCount.incrementAndGet()) {
                case 1 -> "";
                case 2 -> COURIER_OFFER;
                default -> COURIER_OFFER + "," + PICKUP_OFFER;
              };
          var response =
              "{\"content\":[%s],\"number\":0,\"size\":100,\"last\":true,\"totalPages\":1}"
                  .formatted(offers);
          respond(exchange, 200, "application/json", response);
        });
    server.createContext(
        SELLER_OFFER_PATH + "99001",
        exchange -> handleSellerOffer(exchange, "99001", false, courierOffer));
    server.createContext(
        SELLER_OFFER_PATH + "99002",
        exchange -> handleSellerOffer(exchange, "99002", true, pickupOffer));
    server.createContext(
        "/v2/private/manage-listings/uploadListingImage",
        exchange -> handleUploadListingImage(exchange));
    server.createContext("/v2/private/manage-listings", exchange -> handleUpsertListing(exchange));
    server.createContext("/v1/manage-listings", exchange -> handleManageListings(exchange));

    server.start();
    Thread.currentThread().join();
  }

  private static void handleSellerOffer(
      HttpExchange exchange,
      String offerId,
      boolean isPickup,
      AtomicReference<SellerOffer> sellerOffer)
      throws IOException {
    if (exchange.getRequestHeaders().getFirst("Authorization") == null) {
      respond(exchange, 401, "application/json", "{}");
      return;
    }
    var path = exchange.getRequestURI().getPath();
    var method = exchange.getRequestMethod();
    var offerPath = SELLER_OFFER_PATH + offerId;
    if (path.equals(offerPath) && method.equals("GET")) {
      respond(
          exchange, 200, "application/json", sellerOfferJson(offerId, isPickup, sellerOffer.get()));
    } else if (!isPickup && path.equals(offerPath + "/shipping") && method.equals("POST")) {
      var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      var trackingNumber = extractJsonField(body, "trackingNumber");
      var carrier = extractJsonField(body, "trackingCarrier");
      if (trackingNumber == null || !"\"NZ Post\"".equals(carrier)) {
        respond(exchange, 400, "application/json", "{}");
        return;
      }
      var updated =
          sellerOffer.updateAndGet(offer -> new SellerOffer(trackingNumber, offer.leftReview()));
      respond(exchange, 200, "application/json", sellerOfferJson(offerId, false, updated));
    } else if (path.equals(offerPath + "/leave-review") && method.equals("POST")) {
      var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      var rating = extractJsonField(body, "overallRating");
      if (!offerId.equals(extractJsonField(body, "offerId")) || !"5".equals(rating)) {
        respond(exchange, 400, "application/json", "{}");
        return;
      }
      sellerOffer.updateAndGet(offer -> new SellerOffer(offer.trackingNumberJson(), true));
      respond(exchange, 200, "application/json", "{\"overallRating\":" + rating + "}");
    } else {
      respond(exchange, 404, "application/json", "{}");
    }
  }

  private static String sellerOfferJson(String offerId, boolean isPickup, SellerOffer offer) {
    var trackingSent = offer.trackingNumberJson() != null;
    var reviewEligible = (isPickup || trackingSent) && !offer.leftReview();
    var action =
        offer.leftReview() ? "AWAIT_REVIEW" : reviewEligible ? "SEND_REVIEW" : "SEND_TRACKING_CODE";
    var fulfillments =
        trackingSent ? "[{\"trackingNumber\":" + offer.trackingNumberJson() + "}]" : "[]";
    return """
    {"id":%s,"currentAction":"%s","trackingDetailsSent":%s,"shippingTrackingNumber":%s,
     "fulfillments":%s,"reviewEligible":%s,"leftReview":%s}
    """
        .formatted(
            offerId,
            action,
            trackingSent,
            offer.trackingNumberJson(),
            fulfillments,
            reviewEligible,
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
