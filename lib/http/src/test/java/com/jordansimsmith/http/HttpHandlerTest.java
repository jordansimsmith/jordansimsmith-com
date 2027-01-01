package com.jordansimsmith.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent.ProxyRequestContext;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.ForbiddenException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.service.UnauthorizedException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

@NullMarked
public class HttpHandlerTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final HttpResponseFactory responses =
      new HttpResponseFactory.Builder(objectMapper)
          .withAllowedOrigin("https://example.com")
          .build();

  @Test
  void handleRequestShouldDispatchDifferentRequestTypesByMethodAndTemplate() throws Exception {
    // arrange
    var handler =
        builder()
            .get("/scans", FindRequest.class, (ctx, request) -> request, 200)
            .post(
                "/scans",
                CreateRequest.class,
                (ctx, request) -> new Result(ctx.user(), request.name()),
                201)
            .get("/scans/{scan_id}", GetRequest.class, (ctx, request) -> request, 200)
            .build();
    var find = event("GET", "/scans").withQueryStringParameters(Map.of("limit", "20"));
    var create = event("POST", "/scans").withBody("{\"name\":\"first\"}");
    var get = event("GET", "/scans/{scan_id}").withPathParameters(Map.of("scan_id", "scan-1"));

    // act
    var found = handler.handleRequest(find, null);
    var created = handler.handleRequest(create, null);
    var fetched = handler.handleRequest(get, null);

    // assert
    assertThat(found.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(found.getBody()).get("limit").asInt()).isEqualTo(20);
    assertThat(created.getStatusCode()).isEqualTo(201);
    assertThat(objectMapper.readValue(created.getBody(), Result.class))
        .isEqualTo(new Result("jordan", "first"));
    assertThat(objectMapper.readTree(fetched.getBody()).get("scan_id").asText())
        .isEqualTo("scan-1");
    assertThat(created.getHeaders())
        .containsEntry("Access-Control-Allow-Origin", "https://example.com")
        .containsEntry("Content-Type", "application/json; charset=utf-8");
  }

  @Test
  void handleRequestShouldCombinePathAndNestedJsonBeforeConstructingModel() throws Exception {
    // arrange
    var calls = new ArrayList<SelectionRequest>();
    var handler =
        builder()
            .post(
                "/scans/{scan_id}/confirm",
                SelectionRequest.class,
                (ctx, request) -> {
                  calls.add(request);
                  return new EmptyResponse();
                },
                202)
            .build();
    var request =
        event("POST", "/scans/{scan_id}/confirm")
            .withPathParameters(Map.of("scan_id", "path-id"))
            .withBody(
                "{\"scan_id\":{\"ignored\":true},\"rows\":[{\"position\":3,\"external_id\":\"card-1\"}]}");

    // act
    var response = handler.handleRequest(request, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(202);
    assertThat(response.getBody()).isEqualTo("{}");
    assertThat(calls)
        .containsExactly(new SelectionRequest("path-id", List.of(new Selection(3, "card-1"))));
  }

  @Test
  void handleRequestShouldUseRealRestProxyEventMetadata() throws Exception {
    // arrange
    var handler =
        builder()
            .post(
                "/scans/{scan_id}/confirm", SelectionRequest.class, (ctx, request) -> request, 202)
            .build();
    var request =
        objectMapper.readValue(
            """
            {
              "resource":"/scans/{scan_id}/confirm",
              "path":"/scans/scan-1/confirm",
              "httpMethod":"POST",
              "headers":{"authorization":"Basic am9yZGFuOnBhc3N3b3Jk"},
              "requestContext":{"authorizer":{"principalId":"jordan"}},
              "pathParameters":{"scan_id":"scan-1"},
              "body":"{\\\"rows\\\":[]}",
              "isBase64Encoded":false
            }
            """,
            APIGatewayProxyRequestEvent.class);

    // act
    var response = handler.handleRequest(request, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(202);
    assertThat(objectMapper.readTree(response.getBody()).get("scan_id").asText())
        .isEqualTo("scan-1");
  }

  @Test
  void handleRequestShouldRejectUnmatchedOrMissingMetadataBeforeCallingService() {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .get("/scans", FindRequest.class, (ctx, request) -> calls.incrementAndGet(), 200)
            .build();
    var requests =
        List.of(
            event("POST", "/scans"),
            event("GET", "/other"),
            event(null, "/scans"),
            event("GET", null));

    // act and assert
    for (var request : requests) {
      assertThatThrownBy(() -> handler.handleRequest(request, null))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("No registered endpoint");
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldNeverFillMissingPathFromBodyOrQuery() {
    // arrange
    var calls = new AtomicInteger();
    HttpHandler.Operation<SelectionRequest, Integer> operation =
        (ctx, request) -> calls.incrementAndGet();
    var path = "/scans/{scan_id}/confirm";
    var handler =
        builder()
            .get(path, SelectionRequest.class, operation, 200)
            .post(path, SelectionRequest.class, operation, 200)
            .put(path, SelectionRequest.class, operation, 200)
            .patch(path, SelectionRequest.class, operation, 200)
            .delete(path, SelectionRequest.class, operation, 200)
            .build();

    // act and assert
    for (var method : List.of("GET", "POST", "PUT", "PATCH", "DELETE")) {
      var request =
          event(method, path)
              .withQueryStringParameters(Map.of("scan_id", "query-id"))
              .withBody("{\"scan_id\":\"body-id\",\"rows\":[]}");
      var response = handler.handleRequest(request, null);
      assertThat(response.getStatusCode()).isEqualTo(400);
      assertThat(response.getBody()).contains("scan_id is required");
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldCombineAllSourcesWithPathBodyQueryPrecedenceForEveryMethod()
      throws Exception {
    // arrange
    HttpHandler.Operation<CombinedRequest, CombinedRequest> operation = (ctx, request) -> request;
    var path = "/scans/{scan_id}";
    var handler =
        builder()
            .get(path, CombinedRequest.class, operation, 200)
            .post(path, CombinedRequest.class, operation, 200)
            .put(path, CombinedRequest.class, operation, 200)
            .patch(path, CombinedRequest.class, operation, 200)
            .delete(path, CombinedRequest.class, operation, 200)
            .build();

    // act and assert
    for (var method : List.of("GET", "POST", "PUT", "PATCH", "DELETE")) {
      var request =
          event(method, path)
              .withPathParameters(Map.of("scan_id", "path-id"))
              .withQueryStringParameters(
                  Map.of(
                      "scan_id", "query-id",
                      "name", "query-name",
                      "position", "invalid",
                      "continuation", "next",
                      "unknown", "ignored"))
              .withBody(
                  """
                  {
                    "scan_id":"body-id",
                    "name":"body-name",
                    "position":2,
                    "rows":[{"position":3,"external_id":"card-1"}]
                  }
                  """);
      var response = handler.handleRequest(request, null);
      assertThat(response.getStatusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(response.getBody(), CombinedRequest.class))
          .isEqualTo(
              new CombinedRequest(
                  "path-id", "body-name", 2, "next", List.of(new Selection(3, "card-1"))));
    }
  }

  @Test
  void handleRequestShouldAllowQueryFieldsWithoutBodyForEveryMethod() throws Exception {
    // arrange
    HttpHandler.Operation<CreateRequest, CreateRequest> operation = (ctx, request) -> request;
    var handler =
        builder()
            .get("/scans", CreateRequest.class, operation, 200)
            .post("/scans", CreateRequest.class, operation, 200)
            .put("/scans", CreateRequest.class, operation, 200)
            .patch("/scans", CreateRequest.class, operation, 200)
            .delete("/scans", CreateRequest.class, operation, 200)
            .build();

    // act and assert
    for (var method : List.of("GET", "POST", "PUT", "PATCH", "DELETE")) {
      var response =
          handler.handleRequest(
              event(method, "/scans").withQueryStringParameters(Map.of("name", "query-name")),
              null);
      assertThat(response.getStatusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(response.getBody(), CreateRequest.class))
          .isEqualTo(new CreateRequest("query-name"));
    }
  }

  @Test
  void handleRequestShouldRejectSuppliedInvalidBodiesEvenWhenQueryFieldsAreComplete() {
    // arrange
    var calls = new AtomicInteger();
    HttpHandler.Operation<CreateRequest, Integer> operation =
        (ctx, request) -> calls.incrementAndGet();
    var handler =
        builder()
            .get("/scans", CreateRequest.class, operation, 200)
            .post("/scans", CreateRequest.class, operation, 200)
            .put("/scans", CreateRequest.class, operation, 200)
            .patch("/scans", CreateRequest.class, operation, 200)
            .delete("/scans", CreateRequest.class, operation, 200)
            .build();

    // act and assert
    for (var method : List.of("GET", "POST", "PUT", "PATCH", "DELETE")) {
      for (var body : List.of("{", "null", "[]", "1", "\"text\"", "", "{\"unknown\":true}")) {
        var response =
            handler.handleRequest(
                event(method, "/scans")
                    .withQueryStringParameters(Map.of("name", "query-name"))
                    .withBody(body),
                null);
        assertThat(response.getStatusCode()).isEqualTo(400);
      }
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldPreserveExplicitBodyNullInsteadOfUsingQueryValue() throws Exception {
    // arrange
    var handler =
        builder()
            .patch("/optional", OptionalRequest.class, (ctx, request) -> request, 200)
            .get("/count", CountRequest.class, (ctx, request) -> request, 200)
            .build();

    // act
    var optional =
        handler.handleRequest(
            event("PATCH", "/optional")
                .withQueryStringParameters(Map.of("value", "20"))
                .withBody("{\"value\":null}"),
            null);
    var required =
        handler.handleRequest(
            event("GET", "/count")
                .withQueryStringParameters(Map.of("count", "20"))
                .withBody("{\"count\":null}"),
            null);

    // assert
    assertThat(optional.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(optional.getBody()).get("value").isNull()).isTrue();
    assertThat(required.getStatusCode()).isEqualTo(400);
    assertThat(required.getBody()).contains("count is required");
  }

  @Test
  void handleRequestShouldRequireDeclaredPathValuesEvenWhenModelFieldIsNullable() {
    // arrange
    var handler =
        builder()
            .get("/scans/{scan_id}", NullablePathRequest.class, (ctx, request) -> request, 200)
            .build();

    // act
    var response =
        handler.handleRequest(
            event("GET", "/scans/{scan_id}").withBody("{\"scan_id\":\"body-id\"}"), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(400);
    assertThat(response.getBody()).contains("scan_id is required");
  }

  @Test
  void handleRequestShouldAllowMissingAndExplicitlyNullNullableFields() throws Exception {
    // arrange
    var handler =
        builder().post("/optional", OptionalRequest.class, (ctx, request) -> request, 200).build();

    // act
    var absent = handler.handleRequest(event("POST", "/optional").withBody("{}"), null);
    var explicit =
        handler.handleRequest(event("POST", "/optional").withBody("{\"value\":null}"), null);

    // assert
    assertThat(absent.getStatusCode()).isEqualTo(200);
    assertThat(explicit.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(absent.getBody()).get("value").isNull()).isTrue();
    assertThat(objectMapper.readTree(explicit.getBody()).get("value").isNull()).isTrue();
  }

  @Test
  void handleRequestShouldDeserializePopulatedAndEmptyMaps() throws Exception {
    // arrange
    var handler =
        builder().post("/attributes", MapRequest.class, (ctx, request) -> request, 200).build();

    // act
    var populated =
        handler.handleRequest(
            event("POST", "/attributes").withBody("{\"attributes\":{\"colour\":\"blue\"}}"), null);
    var empty =
        handler.handleRequest(event("POST", "/attributes").withBody("{\"attributes\":{}}"), null);

    // assert
    assertThat(populated.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(populated.getBody(), MapRequest.class))
        .isEqualTo(new MapRequest(Map.of("colour", "blue")));
    assertThat(empty.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(empty.getBody(), MapRequest.class))
        .isEqualTo(new MapRequest(Map.of()));
  }

  @Test
  void handleRequestShouldAllowNullableMapsButRejectNullEntries() throws Exception {
    // arrange
    var calls = new ArrayList<OptionalMapRequest>();
    var handler =
        builder()
            .post(
                "/attributes",
                OptionalMapRequest.class,
                (ctx, request) -> {
                  calls.add(request);
                  return request;
                },
                200)
            .build();

    // act and assert
    for (var body : List.of("{}", "{\"attributes\":null}")) {
      var response = handler.handleRequest(event("POST", "/attributes").withBody(body), null);
      assertThat(response.getStatusCode()).isEqualTo(200);
    }
    var invalid =
        handler.handleRequest(
            event("POST", "/attributes").withBody("{\"attributes\":{\"colour\":null}}"), null);
    assertThat(invalid.getStatusCode()).isEqualTo(400);
    assertThat(objectMapper.readTree(invalid.getBody()).get("message").asText())
        .isEqualTo("attributes[\"colour\"] is required");
    assertThat(calls).containsExactly(new OptionalMapRequest(null), new OptionalMapRequest(null));
  }

  @Test
  void handleRequestShouldDeserializeRecordsWithinNestedMapsAndLists() throws Exception {
    // arrange
    var handler =
        builder().post("/groups", NestedMapsRequest.class, (ctx, request) -> request, 200).build();

    // act
    var response =
        handler.handleRequest(
            event("POST", "/groups")
                .withBody(
                    """
                    {"groups":{"batch":[{"row":{"position":0,"external_id":"card-1"}}]}}
                    """),
            null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(response.getBody(), NestedMapsRequest.class))
        .isEqualTo(
            new NestedMapsRequest(
                Map.of("batch", List.of(Map.of("row", new Selection(0, "card-1"))))));
  }

  @Test
  void handleRequestShouldRejectMissingAndNullValuesWithinNestedMapsAndLists() throws Exception {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .post(
                "/groups", NestedMapsRequest.class, (ctx, request) -> calls.incrementAndGet(), 200)
            .build();
    var cases =
        Map.of(
            "{}", "groups is required",
            "{\"groups\":null}", "groups is required",
            "{\"groups\":{\"batch\":null}}", "groups[\"batch\"] is required",
            "{\"groups\":{\"batch\":[null]}}", "groups[\"batch\"][0] is required",
            "{\"groups\":{\"batch\":[{\"row\":null}]}}",
                "groups[\"batch\"][0][\"row\"] is required",
            "{\"groups\":{\"batch\":[{\"row\":{\"position\":0}}]}}",
                "groups[\"batch\"][0][\"row\"].external_id is required");

    // act and assert
    for (var entry : cases.entrySet()) {
      var body = entry.getKey();
      var message = entry.getValue();
      var response = handler.handleRequest(event("POST", "/groups").withBody(body), null);
      assertThat(response.getStatusCode()).isEqualTo(400);
      assertThat(objectMapper.readTree(response.getBody()).get("message").asText())
          .isEqualTo(message);
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldValidateRecursiveRecordsFromTheirActualValues() throws Exception {
    // arrange
    var calls = new ArrayList<RecursiveRequest>();
    var handler =
        builder()
            .post(
                "/recursive",
                RecursiveRequest.class,
                (ctx, request) -> {
                  calls.add(request);
                  return request;
                },
                200)
            .build();

    // act
    var valid =
        handler.handleRequest(
            event("POST", "/recursive")
                .withBody("{\"name\":\"parent\",\"child\":{\"name\":\"child\"}}"),
            null);
    var invalid =
        handler.handleRequest(
            event("POST", "/recursive").withBody("{\"name\":\"parent\",\"child\":{}}"), null);

    // assert
    assertThat(valid.getStatusCode()).isEqualTo(200);
    assertThat(invalid.getStatusCode()).isEqualTo(400);
    assertThat(invalid.getBody()).contains("child.name is required");
    assertThat(calls)
        .containsExactly(new RecursiveRequest("parent", new RecursiveRequest("child", null)));
  }

  @Test
  void handleRequestShouldRejectMissingNullAndNestedRequiredFields() {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .post(
                "/scans/{scan_id}/confirm",
                SelectionRequest.class,
                (ctx, request) -> calls.incrementAndGet(),
                202)
            .build();
    var cases =
        Map.of(
            "{}", "rows is required",
            "{\"rows\":null}", "rows is required",
            "{\"rows\":[null]}", "rows[0] is required",
            "{\"rows\":[{\"external_id\":\"id\"}]}", "invalid request body or parameters",
            "{\"rows\":[{\"position\":null,\"external_id\":\"id\"}]}",
                "invalid request body or parameters",
            "{\"rows\":[{\"position\":3}]}", "rows[0].external_id is required",
            "{\"rows\":[{\"position\":3,\"external_id\":null}]}",
                "rows[0].external_id is required");

    // act and assert
    for (var entry : cases.entrySet()) {
      var body = entry.getKey();
      var message = entry.getValue();
      var response =
          handler.handleRequest(
              event("POST", "/scans/{scan_id}/confirm")
                  .withPathParameters(Map.of("scan_id", "scan-1"))
                  .withBody(body),
              null);
      assertThat(response.getStatusCode()).isEqualTo(400);
      assertThat(response.getBody()).contains(message);
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldRejectInvalidJsonShapesUnknownFieldsAndConversions() {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .post(
                "/scans/{scan_id}/confirm",
                SelectionRequest.class,
                (ctx, request) -> calls.incrementAndGet(),
                202)
            .build();
    var bodies =
        new ArrayList<@Nullable String>(
            List.of(
                "{",
                "null",
                "[]",
                "1",
                "\"text\"",
                "",
                "{\"rows\":{}}",
                "{\"rows\":[1]}",
                "{\"rows\":[],\"unknown\":true}",
                "{\"rows\":[{\"position\":3,\"external_id\":\"id\",\"unknown\":true}]}",
                "{\"rows\":[{\"position\":\"invalid\",\"external_id\":\"id\"}]}"));
    bodies.add(null);

    // act and assert
    for (var body : bodies) {
      var response =
          handler.handleRequest(
              event("POST", "/scans/{scan_id}/confirm")
                  .withPathParameters(Map.of("scan_id", "scan-1"))
                  .withBody(body),
              null);
      assertThat(response.getStatusCode()).isEqualTo(400);
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldBindScalarQueryAndPathValuesAndIgnoreUnknownQueryFields()
      throws Exception {
    // arrange
    var handler =
        builder()
            .get(
                "/scans/{scan_id}/rows/{position}",
                QueryRequest.class,
                (ctx, request) -> request,
                200)
            .build();
    var request =
        event("GET", "/scans/{scan_id}/rows/{position}")
            .withPathParameters(Map.of("scan_id", "opaque+id", "position", "2"))
            .withQueryStringParameters(
                Map.of(
                    "position", "99", "limit", "20", "status", "REVIEWING", "unknown", "ignored"));

    // act
    var response = handler.handleRequest(request, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(response.getBody(), QueryRequest.class))
        .isEqualTo(new QueryRequest("opaque+id", 2, 20, Status.REVIEWING, null));
  }

  @Test
  void handleRequestShouldRejectInvalidScalarQueryValues() {
    // arrange
    var handler =
        builder().get("/scans", FindRequest.class, (ctx, request) -> request, 200).build();

    // act
    var response =
        handler.handleRequest(
            event("GET", "/scans").withQueryStringParameters(Map.of("limit", "invalid")), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(400);
  }

  @Test
  void handleRequestShouldDecodePathValuesOnceAndPreserveLiteralPlusCharacters() throws Exception {
    // arrange
    var handler =
        builder().get("/scans/{scan_id}", GetRequest.class, (ctx, request) -> request, 200).build();
    var cases =
        Map.of(
            "sku%23opaque", "sku#opaque",
            "literal+plus", "literal+plus",
            "encoded%2Bplus", "encoded+plus",
            "opaque%252F%25id", "opaque%2F%id",
            "%E3%82%AB%E3%83%BC%E3%83%89", "カード");

    // act and assert
    for (var entry : cases.entrySet()) {
      var encoded = entry.getKey();
      var decoded = entry.getValue();
      var response =
          handler.handleRequest(
              event("GET", "/scans/{scan_id}").withPathParameters(Map.of("scan_id", encoded)),
              null);
      assertThat(response.getStatusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(response.getBody(), GetRequest.class))
          .isEqualTo(new GetRequest(decoded));
    }
  }

  @Test
  void handleRequestShouldRejectMalformedPathEncodingBeforeCallingService() {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .get(
                "/scans/{scan_id}",
                GetRequest.class,
                (ctx, request) -> calls.incrementAndGet(),
                200)
            .build();

    // act and assert
    for (var value : List.of("sku%", "sku%2", "sku%ZZ")) {
      var response =
          handler.handleRequest(
              event("GET", "/scans/{scan_id}").withPathParameters(Map.of("scan_id", value)), null);
      assertThat(response.getStatusCode()).isEqualTo(400);
      assertThat(response.getBody()).contains("invalid path parameter: scan_id");
    }
    assertThat(calls).hasValue(0);
  }

  @Test
  void handleRequestShouldBindRepeatedQueryValuesInOrderWithoutSplittingOrDeduplicating()
      throws Exception {
    // arrange
    var handler =
        builder()
            .get("/images", RepeatedQueryRequest.class, (ctx, request) -> request, 200)
            .build();
    var values = List.of("a/b", "space id", "comma,id", "a/b");
    var request =
        event("GET", "/images")
            .withQueryStringParameters(Map.of("game", "mtg", "external_ids", "last-value"))
            .withMultiValueQueryStringParameters(
                Map.of("external_ids", values, "unknown", List.of("ignored")));

    // act
    var response = handler.handleRequest(request, null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(response.getBody(), RepeatedQueryRequest.class))
        .isEqualTo(new RepeatedQueryRequest("mtg", values));
  }

  @Test
  void handleRequestShouldBindSingleQueryValuesToListsWhenMultiValueMapIsAbsent() throws Exception {
    // arrange
    var handler =
        builder()
            .get("/images", RepeatedQueryRequest.class, (ctx, request) -> request, 200)
            .build();

    // act
    var response =
        handler.handleRequest(
            event("GET", "/images")
                .withQueryStringParameters(Map.of("game", "mtg", "external_ids", "comma,id")),
            null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(response.getBody(), RepeatedQueryRequest.class))
        .isEqualTo(new RepeatedQueryRequest("mtg", List.of("comma,id")));
  }

  @Test
  void handleRequestShouldLetBodyListsOverrideRepeatedQueryValues() throws Exception {
    // arrange
    var handler =
        builder()
            .post("/images", RepeatedQueryRequest.class, (ctx, request) -> request, 200)
            .build();
    var request =
        event("POST", "/images")
            .withQueryStringParameters(Map.of("game", "mtg"))
            .withMultiValueQueryStringParameters(Map.of("external_ids", List.of("query-id")));

    // act
    var response =
        handler.handleRequest(request.withBody("{\"external_ids\":[\"body-id\"]}"), null);
    var invalid = handler.handleRequest(request.withBody("{\"external_ids\":null}"), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(objectMapper.readValue(response.getBody(), RepeatedQueryRequest.class))
        .isEqualTo(new RepeatedQueryRequest("mtg", List.of("body-id")));
    assertThat(invalid.getStatusCode()).isEqualTo(400);
    assertThat(invalid.getBody()).contains("external_ids is required");
  }

  @Test
  @SuppressWarnings("NullAway")
  void handleRequestShouldConvertRepeatedQueryValuesAndRejectInvalidOrNullElements() {
    // arrange
    var calls = new ArrayList<NumberListRequest>();
    var handler =
        builder()
            .get(
                "/numbers",
                NumberListRequest.class,
                (ctx, request) -> {
                  calls.add(request);
                  return request;
                },
                200)
            .build();
    var nullValues = new ArrayList<@Nullable String>();
    nullValues.add(null);

    // act
    var valid =
        handler.handleRequest(
            event("GET", "/numbers")
                .withMultiValueQueryStringParameters(Map.of("values", List.of("1", "2"))),
            null);

    // assert
    assertThat(valid.getStatusCode()).isEqualTo(200);
    for (var values :
        List.of(
            new ArrayList<@Nullable String>(List.of("invalid")),
            new ArrayList<@Nullable String>(List.of("")),
            nullValues)) {
      var invalid =
          handler.handleRequest(
              event("GET", "/numbers")
                  .withMultiValueQueryStringParameters(Map.of("values", values)),
              null);
      assertThat(invalid.getStatusCode()).isEqualTo(400);
    }
    assertThat(calls).containsExactly(new NumberListRequest(List.of(1, 2)));
  }

  @Test
  void handleRequestShouldUseJacksonScalarTypesForBodyQueryAndPath() throws Exception {
    // arrange
    var handler =
        builder()
            .get("/identifiers/{id}", IdentifierRequest.class, (ctx, request) -> request, 200)
            .get("/identifiers", IdentifierRequest.class, (ctx, request) -> request, 200)
            .post("/identifiers", IdentifierRequest.class, (ctx, request) -> request, 200)
            .build();
    var id = UUID.fromString("486b5012-b8cc-4e69-a67a-f76f0a5f52f1");
    var requests =
        List.of(
            event("GET", "/identifiers/{id}").withPathParameters(Map.of("id", id.toString())),
            event("GET", "/identifiers").withQueryStringParameters(Map.of("id", id.toString())),
            event("POST", "/identifiers").withBody("{\"id\":\"" + id + "\"}"));

    // act and assert
    for (var request : requests) {
      var response = handler.handleRequest(request, null);
      assertThat(response.getStatusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(response.getBody(), IdentifierRequest.class))
          .isEqualTo(new IdentifierRequest(id));
    }
    var invalid =
        handler.handleRequest(
            event("GET", "/identifiers").withQueryStringParameters(Map.of("id", "invalid")), null);
    assertThat(invalid.getStatusCode()).isEqualTo(400);
  }

  @Test
  void handleRequestShouldRejectUnsupportedJacksonTypesOnFirstRequest() {
    // arrange
    var handler =
        builder()
            .post("/unsupported", UnsupportedScalarRequest.class, (ctx, request) -> request, 200)
            .build();

    // act and assert
    assertThatThrownBy(
            () ->
                handler.handleRequest(
                    event("POST", "/unsupported").withBody("{\"value\":{}}"), null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Failed to construct HTTP request model");
  }

  @Test
  void handleRequestShouldAcceptPrimitiveZeroAndRejectAbsentNullAndEmptyValues() {
    // arrange
    var handler =
        builder().post("/positions", PositionRequest.class, (ctx, request) -> request, 200).build();

    // act
    var valid =
        handler.handleRequest(event("POST", "/positions").withBody("{\"position\":0}"), null);

    // assert
    assertThat(valid.getStatusCode()).isEqualTo(200);
    for (var body : List.of("{}", "{\"position\":null}", "{\"position\":\"\"}")) {
      var invalid = handler.handleRequest(event("POST", "/positions").withBody(body), null);
      assertThat(invalid.getStatusCode()).isEqualTo(400);
    }
  }

  @Test
  void handleRequestShouldRejectRequiredValuesCoercedToNull() {
    // arrange
    var handler =
        builder().get("/count", CountRequest.class, (ctx, request) -> request, 200).build();

    // act
    var response =
        handler.handleRequest(
            event("GET", "/count").withQueryStringParameters(Map.of("count", "")), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(400);
    assertThat(response.getBody()).contains("count is required");
  }

  @Test
  void handleRequestShouldValidateModelsIndependentlyOfResponseSerializationSettings() {
    // arrange
    objectMapper.setSerializationInclusion(JsonInclude.Include.NON_DEFAULT);
    var calls = new ArrayList<CountRequest>();
    var handler =
        builder()
            .get(
                "/count",
                CountRequest.class,
                (ctx, request) -> {
                  calls.add(request);
                  return new EmptyResponse();
                },
                200)
            .build();

    // act
    var response =
        handler.handleRequest(
            event("GET", "/count").withQueryStringParameters(Map.of("count", "0")), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(calls).containsExactly(new CountRequest(0));
  }

  @Test
  void handleRequestShouldDecodeBase64JsonAndRejectInvalidBase64() {
    // arrange
    var handler =
        builder().post("/scans", CreateRequest.class, (ctx, request) -> request, 201).build();
    var encoded =
        Base64.getEncoder().encodeToString("{\"name\":\"カード\"}".getBytes(StandardCharsets.UTF_8));

    // act
    var valid =
        handler.handleRequest(
            event("POST", "/scans").withIsBase64Encoded(true).withBody(encoded), null);
    var invalid =
        handler.handleRequest(
            event("POST", "/scans").withIsBase64Encoded(true).withBody("!"), null);
    var invalidUtf8 =
        handler.handleRequest(
            event("POST", "/scans")
                .withIsBase64Encoded(true)
                .withBody(
                    Base64.getEncoder()
                        .encodeToString(
                            new byte[] {
                              '{', '"', 'n', 'a', 'm', 'e', '"', ':', '"', (byte) 0xff, '"', '}'
                            })),
            null);

    // assert
    assertThat(valid.getStatusCode()).isEqualTo(201);
    assertThat(valid.getBody()).contains("カード");
    assertThat(invalid.getStatusCode()).isEqualTo(400);
    assertThat(invalidUtf8.getStatusCode()).isEqualTo(400);
  }

  @Test
  void handleRequestShouldSupportPutPatchDeleteAndPathOnlyPostWithoutBody() {
    // arrange
    var handler =
        builder()
            .put("/scans", CreateRequest.class, (ctx, request) -> request, 200)
            .patch("/scans", CreateRequest.class, (ctx, request) -> request, 200)
            .delete(
                "/scans/{scan_id}", GetRequest.class, (ctx, request) -> new EmptyResponse(), 200)
            .post("/scans/{scan_id}", GetRequest.class, (ctx, request) -> request, 202)
            .build();

    // act and assert
    for (var method : List.of("PUT", "PATCH")) {
      assertThat(
              handler
                  .handleRequest(event(method, "/scans").withBody("{\"name\":\"updated\"}"), null)
                  .getStatusCode())
          .isEqualTo(200);
    }
    for (var method : List.of("DELETE", "POST")) {
      var response =
          handler.handleRequest(
              event(method, "/scans/{scan_id}").withPathParameters(Map.of("scan_id", "scan-1")),
              null);
      assertThat(response.getStatusCode()).isEqualTo(method.equals("POST") ? 202 : 200);
    }
  }

  @Test
  void handleRequestShouldMapServiceExceptions() {
    // arrange
    var exceptions =
        List.of(
            new BadRequestException("bad request"),
            new UnauthorizedException("unauthorized"),
            new ForbiddenException("forbidden"),
            new NotFoundException("not found"),
            new ConflictException("conflict"),
            new ServiceUnavailableException("unavailable"));
    var statuses = List.of(400, 401, 403, 404, 409, 503);

    // act and assert
    for (int index = 0; index < exceptions.size(); index++) {
      var exception = exceptions.get(index);
      var handler =
          builder()
              .get(
                  "/scans",
                  FindRequest.class,
                  (ctx, request) -> {
                    throw exception;
                  },
                  200)
              .build();
      var response = handler.handleRequest(event("GET", "/scans"), null);
      assertThat(response.getStatusCode()).isEqualTo(statuses.get(index));
      assertThat(response.getBody()).contains(exception.getMessage());
    }
  }

  @Test
  @SuppressWarnings("NullAway")
  void handleRequestShouldPropagateUnexpectedServiceFailuresAndNullResponses() {
    // arrange
    var failure = new IllegalStateException("service failure");
    var failing =
        builder()
            .get(
                "/scans",
                FindRequest.class,
                (ctx, request) -> {
                  throw failure;
                },
                200)
            .build();
    var empty = builder().get("/scans", FindRequest.class, (ctx, request) -> null, 200).build();

    // act and assert
    assertThatThrownBy(() -> failing.handleRequest(event("GET", "/scans"), null)).isSameAs(failure);
    assertThatThrownBy(() -> empty.handleRequest(event("GET", "/scans"), null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("Service response");
  }

  @Test
  void handleRequestShouldNotTranslateConstructorBugsIntoClientErrors() {
    // arrange
    var handler =
        builder().post("/broken", BrokenRequest.class, (ctx, request) -> request, 200).build();

    // act and assert
    assertThatThrownBy(
            () ->
                handler.handleRequest(
                    event("POST", "/broken").withBody("{\"name\":\"value\"}"), null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Failed to construct HTTP request model");
  }

  @Test
  void handleRequestShouldPropagateResponseSerializationFailures() {
    // arrange
    var handler =
        builder()
            .get("/scans", FindRequest.class, (ctx, request) -> new BrokenResponse("value"), 200)
            .build();

    // act and assert
    assertThatThrownBy(() -> handler.handleRequest(event("GET", "/scans"), null))
        .isInstanceOf(RuntimeException.class)
        .hasMessage("Failed to serialize response body");
  }

  @Test
  void handleRequestShouldNotChangeSharedObjectMapperConfiguration() throws Exception {
    // arrange
    objectMapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    var handler =
        builder().post("/scans", CreateRequest.class, (ctx, request) -> request, 201).build();
    var body = "{\"name\":\"first\",\"unknown\":true}";

    // act
    var response = handler.handleRequest(event("POST", "/scans").withBody(body), null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(400);
    assertThat(objectMapper.readValue(body, CreateRequest.class))
        .isEqualTo(new CreateRequest("first"));
  }

  @Test
  void buildShouldRejectDuplicateEndpointsAndEmptyRegistrations() {
    // arrange
    var builder = builder().get("/scans", FindRequest.class, (ctx, request) -> request, 200);

    // act and assert
    assertThatThrownBy(
            () -> builder.get("/scans", FindRequest.class, (ctx, request) -> request, 200))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Duplicate endpoint");
    assertThatThrownBy(() -> builder().build()).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void buildShouldRejectInvalidStatusesAndIncompatibleModels() {
    // arrange, act, assert
    for (var status : List.of(199, 204, 205, 300, 400)) {
      assertThatThrownBy(
              () -> builder().get("/scans", FindRequest.class, (ctx, request) -> request, status))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Success status");
    }
    assertThatThrownBy(
            () ->
                builder().get("/scans/{unknown}", GetRequest.class, (ctx, request) -> request, 200))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Route parameters must exist in the request model");
    assertThatThrownBy(
            () ->
                builder()
                    .get("/scans/{rows}", SelectionRequest.class, (ctx, request) -> request, 200))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Path fields must be scalar");
    assertThatThrownBy(
            () ->
                builder()
                    .get(
                        "/attributes/{attributes}",
                        MapRequest.class,
                        (ctx, request) -> request,
                        200))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Path fields must be scalar");
  }

  @Test
  void buildShouldSnapshotRegistrations() {
    // arrange
    var builder = builder().get("/scans", FindRequest.class, (ctx, request) -> request, 200);
    var handler = builder.build();
    builder.get("/other", FindRequest.class, (ctx, request) -> request, 200);

    // act and assert
    assertThatThrownBy(() -> handler.handleRequest(event("GET", "/other"), null))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void handleRequestShouldBindCsvWithQueryFieldsAndDecodeBase64WhenFlagged() throws Exception {
    // arrange
    var handler =
        builder()
            .post(
                "/imports",
                RequestBinding.forType(CsvRequest.class).textBody("csv"),
                (ctx, request) -> request,
                200)
            .get("/scans", FindRequest.class, (ctx, request) -> request, 200)
            .build();
    var csv = "name,quantity\r\nPokémon,2\r\n";
    var encoded = Base64.getEncoder().encodeToString(csv.getBytes(StandardCharsets.UTF_8));

    // act & assert
    for (var headers :
        List.of(
            Map.of("Authorization", "Basic am9yZGFuOnBhc3N3b3Jk"),
            Map.of(
                "Authorization", "Basic am9yZGFuOnBhc3N3b3Jk", "Content-Type", "application/json"),
            Map.of("Authorization", "Basic am9yZGFuOnBhc3N3b3Jk", "Content-Type", "text/csv"))) {
      for (var base64 : List.of(false, true)) {
        var response =
            handler.handleRequest(
                event("POST", "/imports")
                    .withHeaders(headers)
                    .withQueryStringParameters(
                        Map.of("operation_id", "operation-1", "game", "mtg", "csv", "ignored"))
                    .withBody(base64 ? encoded : csv)
                    .withIsBase64Encoded(base64),
                null);
        assertThat(response.getStatusCode()).isEqualTo(200);
        assertThat(objectMapper.readValue(response.getBody(), CsvRequest.class))
            .isEqualTo(new CsvRequest("operation-1", "mtg", csv, null));
      }
    }
    assertThat(handler.handleRequest(event("GET", "/scans"), null).getStatusCode()).isEqualTo(200);
  }

  @Test
  void handleRequestShouldBindBinaryBytesWithPathAndQueryFields() throws Exception {
    // arrange
    var calls = new ArrayList<PhotoRequest>();
    var bytes = new byte[] {(byte) 0xff, (byte) 0xd8, 0, 10, (byte) 0xff};
    var handler =
        builder()
            .post(
                "/imports/{import_id}/rows/{position}/photos",
                RequestBinding.forType(PhotoRequest.class).binaryBody("photo_bytes"),
                (ctx, request) -> {
                  calls.add(request);
                  return new EmptyResponse();
                },
                200)
            .build();

    // act
    var response =
        handler.handleRequest(
            event("POST", "/imports/{import_id}/rows/{position}/photos")
                .withQueryStringParameters(Map.of("position", "99", "label", "front"))
                .withPathParameters(Map.of("import_id", "import%2F1", "position", "2"))
                .withBody(Base64.getEncoder().encodeToString(bytes))
                .withIsBase64Encoded(true),
            null);

    // assert
    assertThat(response.getStatusCode()).isEqualTo(200);
    assertThat(response.getBody()).isEqualTo("{}");
    assertThat(calls).hasSize(1);
    assertThat(calls.getFirst().importId()).isEqualTo("import/1");
    assertThat(calls.getFirst().position()).isEqualTo(2);
    assertThat(calls.getFirst().label()).isEqualTo("front");
    assertThat(calls.getFirst().photoBytes()).containsExactly(bytes);
  }

  @Test
  void handleRequestShouldRejectInvalidRawBodiesBeforeCallingService() {
    // arrange
    var calls = new AtomicInteger();
    var handler =
        builder()
            .post(
                "/imports",
                RequestBinding.forType(CsvRequest.class).textBody("csv"),
                (ctx, request) -> {
                  calls.incrementAndGet();
                  return new EmptyResponse();
                },
                200)
            .build();
    var requests =
        List.of(
            event("POST", "/imports")
                .withQueryStringParameters(
                    Map.of(
                        "operation_id",
                        "operation-1",
                        "game",
                        "mtg",
                        "csv",
                        "cannot replace the body")),
            event("POST", "/imports")
                .withQueryStringParameters(Map.of("operation_id", "operation-1", "game", "mtg"))
                .withBody("!")
                .withIsBase64Encoded(true),
            event("POST", "/imports")
                .withBody("name,quantity")
                .withQueryStringParameters(Map.of("game", "mtg")));

    // act & assert
    for (var request : requests) {
      assertThat(handler.handleRequest(request, null).getStatusCode()).isEqualTo(400);
    }
    assertThat(calls.get()).isZero();
  }

  @Test
  void buildShouldRejectRawBodyFieldsWithInvalidNamesTypesOrPathBindings() {
    // arrange, act & assert
    for (var binding :
        List.of(
            RequestBinding.forType(CsvRequest.class).textBody("missing"),
            RequestBinding.forType(CsvRequest.class).binaryBody("csv"))) {
      assertThatThrownBy(() -> builder().post("/imports", binding, (ctx, request) -> request, 200))
          .isInstanceOf(IllegalArgumentException.class);
    }
    assertThatThrownBy(
            () ->
                builder()
                    .post(
                        "/imports/{csv}",
                        RequestBinding.forType(CsvRequest.class).textBody("csv"),
                        (ctx, request) -> request,
                        200))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                builder()
                    .post(
                        "/photos",
                        RequestBinding.forType(PhotoRequest.class).textBody("photo_bytes"),
                        (ctx, request) -> request,
                        200))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private record CsvRequest(
      @JsonProperty("operation_id") String operationId,
      String game,
      String csv,
      @Nullable String filename) {}

  private record PhotoRequest(
      @JsonProperty("import_id") String importId,
      int position,
      @JsonProperty("photo_bytes") byte[] photoBytes,
      @Nullable String label) {}

  private HttpHandler.Builder builder() {
    return HttpHandler.builder(objectMapper, new RequestContextFactory(), responses);
  }

  private static APIGatewayProxyRequestEvent event(
      @Nullable String method, @Nullable String resource) {
    var requestContext = new ProxyRequestContext();
    requestContext.setAuthorizer(Map.of("principalId", "jordan"));
    return new APIGatewayProxyRequestEvent()
        .withHttpMethod(method)
        .withResource(resource)
        .withRequestContext(requestContext);
  }

  private record FindRequest(@Nullable Integer limit, @Nullable String continuation) {}

  private record CreateRequest(String name) {}

  private record GetRequest(@JsonProperty("scan_id") String scanId) {}

  private record SelectionRequest(@JsonProperty("scan_id") String scanId, List<Selection> rows) {}

  private record Selection(int position, @JsonProperty("external_id") String externalId) {}

  private record CombinedRequest(
      @JsonProperty("scan_id") String scanId,
      String name,
      int position,
      @Nullable String continuation,
      List<Selection> rows) {}

  private record NullablePathRequest(@JsonProperty("scan_id") @Nullable String scanId) {}

  private record OptionalRequest(@Nullable Integer value) {}

  private record CountRequest(Integer count) {}

  private record PositionRequest(int position) {}

  private record IdentifierRequest(UUID id) {}

  private record RepeatedQueryRequest(
      String game, @JsonProperty("external_ids") List<String> externalIds) {}

  private record NumberListRequest(List<Integer> values) {}

  private record QueryRequest(
      @JsonProperty("scan_id") String scanId,
      int position,
      @Nullable Integer limit,
      Status status,
      @Nullable String continuation) {}

  private enum Status {
    REVIEWING
  }

  private record Result(String user, String name) {}

  private record EmptyResponse() {}

  private record MapRequest(Map<String, String> attributes) {}

  private record OptionalMapRequest(@Nullable Map<String, String> attributes) {}

  private record NestedMapsRequest(Map<String, List<Map<String, Selection>>> groups) {}

  private record UnsupportedScalarRequest(UnsupportedValue value) {}

  private interface UnsupportedValue {}

  private record RecursiveRequest(String name, @Nullable RecursiveRequest child) {}

  public record BrokenRequest(String name) {
    public BrokenRequest {
      throw new IllegalStateException("constructor bug");
    }
  }

  public record BrokenResponse(String value) {
    public String value() {
      throw new IllegalStateException("response accessor bug");
    }
  }
}
