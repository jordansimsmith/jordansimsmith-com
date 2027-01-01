package com.jordansimsmith.tcginventory.fetchtcg.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCatalogCardsRequest;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@NullMarked
public class HttpFetchTcgClientIntegrationTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final List<Integer> requestedPages = new ArrayList<>();
  private final AtomicInteger pacerCalls = new AtomicInteger();
  private final RequestContext ctx = new RequestContext("catalog-worker");
  private HttpServer server;
  private HttpFetchTcgClient client;
  private FindCatalogCardsService service;
  private int status = 200;
  private int failures;
  private int totalProducts = 201;
  private @Nullable String retryAfter;
  private String printVersionCode = "MBP";
  private String printFinish = "foil";
  private String expectedProviderGameId = "pkcn";
  private boolean invalidPagination;
  private boolean missingOptionalMetadata;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/v1/advanced-search",
        exchange -> {
          var request = objectMapper.readTree(exchange.getRequestBody());
          var offset = request.required("pageOffset").intValue();
          requestedPages.add(offset);
          assertThat(exchange.getRequestMethod()).isEqualTo("POST");
          assertThat(exchange.getRequestURI().getQuery()).isEqualTo("currencyCode=NZD");
          assertThat(request.required("gameIds").get(0).textValue())
              .isEqualTo(expectedProviderGameId);
          assertThat(request.required("pageSize").intValue()).isEqualTo(100);
          assertThat(request.has("sort")).isFalse();
          var responseStatus = failures-- > 0 ? status : 200;
          if (retryAfter != null) {
            exchange.getResponseHeaders().set("Retry-After", retryAfter);
          }
          var bytes = objectMapper.writeValueAsBytes(page(offset));
          exchange.sendResponseHeaders(responseStatus, bytes.length);
          try (var output = exchange.getResponseBody()) {
            output.write(bytes);
          }
        });
    server.start();
    client =
        new HttpFetchTcgClient(
            URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
            HttpClient.newHttpClient(),
            objectMapper,
            pacerCalls::incrementAndGet);
    service = new FindCatalogCardsService(client);
  }

  @AfterEach
  void tearDown() {
    server.stop(0);
  }

  @Test
  void findCatalogCardsShouldExposeTypedCardsAndPaginationThroughService() throws Exception {
    // arrange
    var request = new FindCatalogCardsRequest("pokemon_cn", 100, null);

    // act
    var first = service.findCatalogCards(ctx, request);
    var second =
        service.findCatalogCards(
            ctx, new FindCatalogCardsRequest("pokemon_cn", 100, first.nextContinuation()));
    var last =
        service.findCatalogCards(
            ctx, new FindCatalogCardsRequest("pokemon_cn", 100, second.nextContinuation()));

    // assert
    assertThat(first.cards()).hasSize(100);
    assertThat(first.totalCards()).isEqualTo(201);
    assertThat(first.totalPages()).isEqualTo(3);
    assertThat(first.nextContinuation()).isEqualTo("1");
    var card = first.cards().getFirst();
    assertThat(card.id()).isEqualTo("pkcn:0");
    assertThat(card.name()).isEqualTo("Bulbasaur");
    assertThat(card.finishId()).isEqualTo("holofoil");
    assertThat(card.backImageLargeUrl()).isNull();
    assertThat(card.set().id()).isEqualTo("5548");
    assertThat(card.set().code()).isNull();
    assertThat(card.collectorNumber()).isEqualTo("001/151");
    assertThat(Objects.requireNonNull(card.printVersion()).code()).isEqualTo("MBP");
    assertThat(card.externalReferences()).containsEntry("tcgId", "511042");
    assertThat(card.cardGroupId()).isEqualTo(255647);
    assertThat(last.cards()).hasSize(1);
    assertThat(last.pageNumber()).isEqualTo(2);
    assertThat(last.nextContinuation()).isNull();
    assertThat(requestedPages).containsExactly(0, 1, 2);
    assertThat(pacerCalls.get()).isEqualTo(3);
  }

  @Test
  void findCatalogCardsShouldPreserveNamesAcrossPrintVersionsAndNormalizeFinishes()
      throws ServiceException {
    // arrange
    for (var code : List.of("standard", "PBP", "MBP", "other")) {
      printVersionCode = code;
      printFinish = code.equals("standard") ? "normal" : "foil";
      missingOptionalMetadata = true;

      // act
      var card =
          service
              .findCatalogCards(ctx, new FindCatalogCardsRequest("pokemon_cn", 100, null))
              .cards()
              .getFirst();

      // assert
      assertThat(card.name()).isEqualTo("Bulbasaur");
      assertThat(card.finishId()).isEqualTo(code.equals("standard") ? "normal" : "holofoil");
    }
  }

  @Test
  void findCatalogCardsShouldRejectFinishMissingFromGameTranslation() {
    // arrange
    printFinish = "etched";

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCatalogCards(ctx, new FindCatalogCardsRequest("pokemon_cn", 100, null)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("unsupported FetchTCG finish etched for game pkcn");
    assertThat(requestedPages).containsExactly(0);
  }

  @Test
  void findCatalogCardsShouldDeserializeProviderFieldsWithoutNormalizing() throws ServiceException {
    // act
    var page = client.findCatalogCards("pkcn", 100, 0);
    var card = page.content().getFirst();

    // assert
    assertThat(card.name()).isEqualTo("Bulbasaur");
    assertThat(Objects.requireNonNull(card.printFinish()).name()).isEqualTo("foil");
    assertThat(Objects.requireNonNull(card.printVersion()).code()).isEqualTo("MBP");
    assertThat(card.backImageLargeUrl())
        .isEqualTo("https://storage.googleapis.com/fetch-cards/missing.png");
    assertThat(page.totalElements()).isEqualTo(201);
  }

  @Test
  void findCatalogCardsShouldUseExistingRateLimitHandling() {
    // arrange
    status = 429;
    failures = 1;
    retryAfter = "2";

    // act / assert
    assertThatThrownBy(() -> client.findCatalogCards("pkcn", 100, 0))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG catalog search is temporarily unavailable");
    assertThat(requestedPages).containsExactly(0);
    assertThat(pacerCalls.get()).isEqualTo(1);
  }

  @Test
  void findCatalogCardsShouldBoundServerRetriesAndRejectClientErrorsImmediately() {
    // arrange
    status = 503;
    failures = 4;

    // act / assert
    assertThatThrownBy(() -> client.findCatalogCards("pkcn", 100, 0))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG catalog search is temporarily unavailable");
    assertThat(requestedPages).hasSize(4);

    // arrange
    status = 400;
    failures = 1;

    // act / assert
    assertThatThrownBy(() -> client.findCatalogCards("pkcn", 100, 0))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG catalog search is temporarily unavailable");
    assertThat(requestedPages).hasSize(5);
    assertThat(pacerCalls.get()).isEqualTo(5);
  }

  @Test
  void findCatalogCardsShouldRejectUnexpectedPageThroughService() {
    // arrange
    invalidPagination = true;

    // act / assert
    assertThatThrownBy(
            () ->
                service.findCatalogCards(ctx, new FindCatalogCardsRequest("pokemon_cn", 100, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("unexpected page");
    assertThat(requestedPages).containsExactly(0);
  }

  @Test
  void findCatalogCardsShouldPreserveCardsWithoutExternalReferencesOrPrintVersionNames()
      throws ServiceException {
    // arrange
    missingOptionalMetadata = true;

    // act
    var result =
        service.findCatalogCards(ctx, new FindCatalogCardsRequest("pokemon_cn", 100, null));

    // assert
    assertThat(result.cards())
        .hasSize(100)
        .allSatisfy(
            card -> {
              assertThat(card.externalReferences()).isEmpty();
              assertThat(Objects.requireNonNull(card.printVersion()).code()).isEqualTo("MBP");
              assertThat(card.printVersion().name()).isNull();
            });
  }

  @Test
  void findCatalogCardsShouldMapEverySupportedGamesFinishIds() throws ServiceException {
    // arrange
    var mappings =
        List.of(
            new String[] {"mtg", "mtg", "normal", "normal"},
            new String[] {"mtg", "mtg", "foil", "foil"},
            new String[] {"pokemon", "poke", "normal", "normal"},
            new String[] {"pokemon", "poke", "holo", "holofoil"},
            new String[] {"pokemon", "poke", "rev-holo", "reverse_holofoil"},
            new String[] {"pokemon", "poke", "1st-ed-hf", "holofoil"},
            new String[] {"pokemon", "poke", "unl-hf", "holofoil"},
            new String[] {"pokemon_jp", "pkjp", "normal", "normal"},
            new String[] {"pokemon_jp", "pkjp", "foil", "holofoil"},
            new String[] {"pokemon_jp", "pkjp", "1st Edition", "normal"},
            new String[] {"pokemon_jp", "pkjp", "unl", "normal"},
            new String[] {"pokemon_jp", "pkjp", "1st Edition Holofoil", "holofoil"},
            new String[] {"pokemon_jp", "pkjp", "Unlimited Holofoil", "holofoil"},
            new String[] {"pokemon_cn", "pkcn", "normal", "normal"},
            new String[] {"pokemon_cn", "pkcn", "foil", "holofoil"},
            new String[] {"riftbound", "rift", "normal", "normal"},
            new String[] {"riftbound", "rift", "foil", "foil"});

    // act / assert
    for (var mapping : mappings) {
      var gameId = mapping[0];
      expectedProviderGameId = mapping[1];
      printFinish = mapping[2];
      var card =
          service
              .findCatalogCards(ctx, new FindCatalogCardsRequest(gameId, 100, null))
              .cards()
              .getFirst();

      assertThat(card.finishId()).isEqualTo(mapping[3]);
    }
  }

  private JsonNode page(int offset) {
    var body = objectMapper.createObjectNode();
    var page = body.putObject("searchResults");
    var pages = (totalProducts + 99) / 100;
    var count = Math.min(100, totalProducts - offset * 100);
    page.put("number", invalidPagination ? offset + 1 : offset)
        .put("size", 100)
        .put("totalPages", pages)
        .put("totalElements", totalProducts)
        .put("numberOfElements", count)
        .put("last", offset == pages - 1);
    var rows = page.putArray("content");
    for (var index = 0; index < count; index++) {
      var id = offset * 100 + index;
      var row = rows.addObject();
      row.put("id", "pkcn:" + id).put("name", "Bulbasaur").put("cardCode", "001/151");
      row.putObject("game").put("id", expectedProviderGameId);
      row.putObject("set")
          .put("id", 5548)
          .put("displayName", "Collect 151")
          .put("gameId", expectedProviderGameId)
          .putNull("setCode");
      row.putObject("printVersion").put("code", printVersionCode).put("name", printVersionCode);
      row.putObject("printFinish").put("name", printFinish);
      row.putObject("externalReferences").put("tcgId", "511042");
      row.put("cardGroupId", 255647);
      row.put("frontImageLargeUrl", "https://images.example/" + id + ".png");
      row.put("backImageLargeUrl", "https://storage.googleapis.com/fetch-cards/missing.png");
      if (missingOptionalMetadata) {
        row.remove("externalReferences");
        ((ObjectNode) row.required("printVersion")).remove("name");
      }
    }
    return body;
  }
}
