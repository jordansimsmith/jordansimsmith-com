package com.jordansimsmith.tcginventory.fetchtcg.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.secrets.FakeSecrets;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.GetOfferResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.TrackingCarrier;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferReviewRequest;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateOfferTrackingRequest;
import com.jordansimsmith.time.FakeClock;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@NullMarked
public class FetchTcgSellerFulfillmentIntegrationTest {
  private record Reply(int status, String body) {}

  private record SellerRequest(String method, String path, String authorization, JsonNode body) {}

  private static final RequestContext CTX = new RequestContext("seller");
  private static final long OFFER_ID = 5_000_000_001L;
  private static final String OFFER_PATH = "/v1/private/market/offers/seller/5000000001";
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final ConcurrentLinkedQueue<Reply> replies = new ConcurrentLinkedQueue<>();
  private final ConcurrentLinkedQueue<SellerRequest> requests = new ConcurrentLinkedQueue<>();
  private HttpServer server;
  private GetOfferService getOfferService;
  private UpdateOfferTrackingService updateOfferTrackingService;
  private UpdateOfferReviewService updateOfferReviewService;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/token",
        exchange ->
            respond(
                exchange,
                new Reply(
                    200,
                    "{\"id_token\":\"seller-bearer\",\"refresh_token\":\"refresh\",\"expires_in\":\"3600\"}")));
    server.createContext(
        "/v1/private/market/offers/seller/",
        exchange -> {
          requests.add(
              new SellerRequest(
                  exchange.getRequestMethod(),
                  Objects.requireNonNull(exchange.getRequestURI().getPath()),
                  exchange.getRequestHeaders().getFirst("Authorization"),
                  objectMapper.readTree(exchange.getRequestBody())));
          respond(exchange, replies.remove());
        });
    server.start();

    var baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    var httpClient = HttpClient.newHttpClient();
    var secrets = new FakeSecrets();
    secrets.set("tcg_inventory", "{\"seller\":\"refresh\"}");
    var tokenProvider =
        new FetchTcgTokenProvider(
            new HttpFetchTcgTokenExchange(baseUri.resolve("/token"), httpClient, objectMapper),
            new FetchTcgCredentialStore(secrets, objectMapper),
            new FakeClock());
    var client = new HttpFetchTcgClient(baseUri, httpClient, objectMapper, () -> {});
    getOfferService = new GetOfferService(tokenProvider, client);
    updateOfferTrackingService = new UpdateOfferTrackingService(tokenProvider, client);
    updateOfferReviewService = new UpdateOfferReviewService(tokenProvider, client);
  }

  @AfterEach
  void tearDown() {
    server.stop(0);
  }

  @Test
  void getOfferShouldRetryServerErrorAndPreserveFulfillmentFields() throws ServiceException {
    // arrange
    replies.add(new Reply(503, "{}"));
    replies.add(
        new Reply(
            200,
            """
            {"id":5000000001,"currentAction":"SEND_REVIEW","trackingDetailsSent":true,
             "shippingTrackingNumber":"000NzA","fulfillments":[{"trackingNumber":"000NzA","status":"SHIPPED"}],
             "reviewEligible":true,"leftReview":false,"unrelatedField":"ignored"}
            """));

    // act
    var offer = getOfferService.getOffer(CTX, new GetOfferRequest(OFFER_ID));

    // assert
    assertThat(requests)
        .hasSize(2)
        .allSatisfy(
            request -> {
              assertThat(request.method()).isEqualTo("GET");
              assertThat(request.path()).isEqualTo(OFFER_PATH);
              assertThat(request.authorization()).isEqualTo("Bearer seller-bearer");
            });
    assertThat(offer.offerId()).isEqualTo(OFFER_ID);
    assertThat(offer.trackingEligible()).isFalse();
    assertThat(offer.trackingSent()).isTrue();
    assertThat(offer.trackingNumber()).isEqualTo("000NzA");
    assertThat(offer.fulfillments()).containsExactly(new GetOfferResponse.Fulfillment("000NzA"));
    assertThat(offer.reviewEligible()).isTrue();
    assertThat(offer.reviewSubmitted()).isFalse();
  }

  @Test
  void getOfferShouldExposeTrackingEligibilityWhenFetchRequestsTracking() throws ServiceException {
    // arrange
    replies.add(new Reply(200, "{\"id\":5000000001,\"currentAction\":\"SEND_TRACKING_CODE\"}"));

    // act
    var offer = getOfferService.getOffer(CTX, new GetOfferRequest(OFFER_ID));

    // assert
    assertThat(offer.trackingEligible()).isTrue();
  }

  @Test
  void getOfferShouldPreserveAbsentProviderFields() throws ServiceException {
    // arrange
    replies.add(new Reply(200, "{\"id\":5000000001}"));

    // act
    var offer = getOfferService.getOffer(CTX, new GetOfferRequest(OFFER_ID));

    // assert
    assertThat(offer).isEqualTo(new GetOfferResponse(OFFER_ID, null, null, null, null, null, null));
  }

  @Test
  void getOfferShouldRejectMismatchedOfferId() {
    // arrange
    replies.add(new Reply(200, "{\"id\":1}"));

    // act / assert
    assertThatThrownBy(() -> getOfferService.getOffer(CTX, new GetOfferRequest(OFFER_ID)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("did not match the requested offer");
  }

  @Test
  void sellerWritesShouldSendExactAuthenticatedPayloads() throws ServiceException, IOException {
    // arrange
    replies.add(new Reply(200, "{}"));
    replies.add(new Reply(200, "{}"));
    replies.add(new Reply(200, "{}"));

    // act
    updateOfferTrackingService.updateOfferTracking(
        CTX, new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.NZ_POST, "000NzA"));
    updateOfferTrackingService.updateOfferTracking(
        CTX, new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.OTHER, "000NzA"));
    updateOfferReviewService.updateOfferReview(CTX, new UpdateOfferReviewRequest(OFFER_ID, 5));

    // assert
    assertThat(requests)
        .containsExactly(
            new SellerRequest(
                "POST",
                OFFER_PATH + "/shipping",
                "Bearer seller-bearer",
                objectMapper.readTree(
                    "{\"trackingCarrier\":\"NZ Post\",\"trackingNumber\":\"000NzA\"}")),
            new SellerRequest(
                "POST",
                OFFER_PATH + "/shipping",
                "Bearer seller-bearer",
                objectMapper.readTree(
                    "{\"trackingCarrier\":\"Other\",\"trackingNumber\":\"000NzA\"}")),
            new SellerRequest(
                "POST",
                OFFER_PATH + "/leave-review",
                "Bearer seller-bearer",
                objectMapper.readTree("{\"offerId\":5000000001,\"overallRating\":5}")));
  }

  @Test
  void sellerWritesShouldPropagateServerErrorsAfterOneAttempt() {
    // arrange
    replies.add(new Reply(503, "{}"));
    replies.add(new Reply(502, "{}"));

    // act / assert
    assertThatThrownBy(
            () ->
                updateOfferTrackingService.updateOfferTracking(
                    CTX, new UpdateOfferTrackingRequest(OFFER_ID, TrackingCarrier.OTHER, "000NzA")))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG seller offer tracking update is temporarily unavailable");
    assertThatThrownBy(
            () ->
                updateOfferReviewService.updateOfferReview(
                    CTX, new UpdateOfferReviewRequest(OFFER_ID, 5)))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG buyer review creation is temporarily unavailable");
    assertThat(requests)
        .extracting(SellerRequest::path)
        .containsExactly(OFFER_PATH + "/shipping", OFFER_PATH + "/leave-review");
  }

  @Test
  void updateOfferReviewShouldRejectOutOfRangeRatingBeforeRequest() {
    // act / assert
    assertThatThrownBy(
            () ->
                updateOfferReviewService.updateOfferReview(
                    CTX, new UpdateOfferReviewRequest(OFFER_ID, 6)))
        .isInstanceOf(BadRequestException.class);
    assertThat(requests).isEmpty();
  }

  @Test
  void getOfferShouldReportAnUnavailableOfferOrRejectedCredentials() {
    // arrange
    replies.add(new Reply(404, "{}"));
    replies.add(new Reply(403, "{}"));
    var request = new GetOfferRequest(OFFER_ID);

    // act / assert
    assertThatThrownBy(() -> getOfferService.getOffer(CTX, request))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("FetchTCG seller offer lookup returned 404");
    assertThatThrownBy(() -> getOfferService.getOffer(CTX, request))
        .isInstanceOf(ConflictException.class)
        .hasMessageContaining("re-save your FetchTCG refresh token");
  }

  private static void respond(HttpExchange exchange, Reply reply) throws IOException {
    var body = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json");
    exchange.sendResponseHeaders(reply.status(), body.length);
    try (var output = exchange.getResponseBody()) {
      output.write(body);
    }
  }
}
