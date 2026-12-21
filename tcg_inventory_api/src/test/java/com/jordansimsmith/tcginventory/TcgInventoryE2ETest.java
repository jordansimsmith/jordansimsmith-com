package com.jordansimsmith.tcginventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.tcginventory.fetchtcg.FetchTcgStubContainer;
import com.jordansimsmith.tcginventory.fetchtcg.FirebaseStubContainer;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Network;

public class TcgInventoryE2ETest {
  private static final String AUTH_HEADER =
      "Basic "
          + Base64.getEncoder().encodeToString("jordan:password".getBytes(StandardCharsets.UTF_8));

  private static final String HIT_SCRYFALL_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
  private static final String HIT_SKU_ID = "mtg#scryfall#" + HIT_SCRYFALL_ID + "#normal#NM";

  private static final String CSV_BODY =
      "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Condition,Language\n"
          + "Test Hit,DOM,Dominaria,1,normal,2,"
          + HIT_SCRYFALL_ID
          + ",near_mint,en\n"
          + "Test Card B,DOM,Dominaria,169,normal,1,a1b2c3d4-e5f6-7890-abcd-ef1234567890,"
          + "near_mint,en\n";

  private static final String CHEAP_CSV_BODY =
      "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Condition,Language\n"
          + "Test Card B,DOM,Dominaria,169,normal,1,a1b2c3d4-e5f6-7890-abcd-ef1234567890,"
          + "near_mint,en\n";

  private static final byte[] FRONT_JPEG =
      new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9};
  private static final byte[] BACK_JPEG =
      new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, (byte) 0x00};
  private static final byte[] UNIT_TWO_JPEG =
      new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE1, (byte) 0x00};

  private static final String STUB_IMAGE_1 = "https://listing-img.fetchtcg.com/stub/listing/1.jpg";
  private static final String STUB_IMAGE_2 = "https://listing-img.fetchtcg.com/stub/listing/2.jpg";
  private static final String STUB_IMAGE_3 = "https://listing-img.fetchtcg.com/stub/listing/3.jpg";
  private static final String SCRYFALL_ID = "4eaac4fd-95f5-4f38-b593-0101e79a20f9";

  private static final Network NETWORK = Network.newNetwork();

  private static final FetchTcgStubContainer fetchTcgStubContainer =
      new FetchTcgStubContainer().withNetwork(NETWORK);

  private static final FirebaseStubContainer firebaseStubContainer =
      new FirebaseStubContainer().withNetwork(NETWORK);

  private static final TcgInventoryContainer tcgInventoryContainer =
      new TcgInventoryContainer()
          .withNetwork(NETWORK)
          .withEnv("LAMBDA_KEEPALIVE_MS", "30000")
          .withEnv("FETCHTCG_BASE_URL", fetchTcgStubContainer.getEndpoint().toString())
          .withEnv("FIREBASE_TOKEN_URL", firebaseStubContainer.getEndpoint() + "/v1/token");

  private HttpClient httpClient;
  private ObjectMapper objectMapper;
  private URI apiUrl;

  @BeforeAll
  static void setUpBeforeClass() {
    fetchTcgStubContainer.start();
    firebaseStubContainer.start();
    tcgInventoryContainer.start();
  }

  @AfterAll
  static void tearDownAfterClass() {
    tcgInventoryContainer.stop();
    firebaseStubContainer.stop();
    fetchTcgStubContainer.stop();
    NETWORK.close();
  }

  @BeforeEach
  void setUp() {
    httpClient = HttpClient.newHttpClient();
    objectMapper = new ObjectMapper();
    apiUrl = tcgInventoryContainer.getApiUrl();
  }

  @Test
  void fullLoopImportToOrderConfirm() throws IOException, InterruptedException {
    // arrange / act - verify FetchTCG account and credential routes with an isolated user
    var fetchTcgUser = "fetchtcg-endpoint-test";
    var missingAccountResponse = sendAsUser("GET", "/fetchtcg/account", "", fetchTcgUser);
    var invalidCredentialsResponse = sendAsUser("PUT", "/fetchtcg/credentials", "", fetchTcgUser);
    var saveCredentialsResponse =
        sendAsUser(
            "PUT",
            "/fetchtcg/credentials",
            "{\"refresh_token\":\"candidate-token\"}",
            fetchTcgUser);

    // assert
    assertThat(missingAccountResponse.statusCode()).isEqualTo(404);
    assertThat(invalidCredentialsResponse.statusCode()).isEqualTo(400);
    assertThat(saveCredentialsResponse.statusCode()).isEqualTo(200);
    var savedAccount = objectMapper.readTree(saveCredentialsResponse.body());
    assertThat(savedAccount.size()).isEqualTo(2);
    assertThat(savedAccount.has("seller_username")).isTrue();
    assertThat(savedAccount.has("credentials_updated_at")).isTrue();
    assertThat(savedAccount.get("seller_username").asText()).isEqualTo("jordan");
    assertThat(savedAccount.get("credentials_updated_at").isIntegralNumber()).isTrue();

    var trackingUpdateResponse =
        sendAsUser(
            "PATCH", "/orders/settings", "{\"track_orders_after\":1723363200}", fetchTcgUser);
    assertThat(trackingUpdateResponse.statusCode()).isEqualTo(200);
    var settingsResponse = sendAsUser("GET", "/orders/settings", "", fetchTcgUser);
    assertThat(settingsResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(settingsResponse.body()))
        .isEqualTo(objectMapper.readTree("{\"track_orders_after\":1723363200}"));

    // arrange - verify the authenticated pricing configuration round-trip
    var defaultResponse = get("/pricing");
    assertThat(defaultResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(defaultResponse.body()).get("price_floor").asText())
        .isEqualTo("0.25");

    var updateResponse = patch("/pricing", "{\"price_floor\":\"0.75\"}");
    assertThat(updateResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(updateResponse.body()).get("price_floor").asText())
        .isEqualTo("0.75");

    var savedResponse = get("/pricing");
    assertThat(savedResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(savedResponse.body()).get("price_floor").asText())
        .isEqualTo("0.75");

    // arrange / act - fetch registered game metadata through the local API route
    var gamesResponse = get("/games");

    // assert
    assertThat(gamesResponse.statusCode()).isEqualTo(200);
    var registeredGames = objectMapper.readTree(gamesResponse.body()).get("games");
    assertThat(registeredGames).hasSize(4);
    assertThat(registeredGames.get(0).get("id").asText()).isEqualTo("mtg");
    assertThat(registeredGames.get(1).get("id").asText()).isEqualTo("pokemon");
    assertThat(registeredGames.get(1).get("scan_confirmation_name_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("promo"));
    assertThat(registeredGames.get(1).get("scan_confirmation_set_keywords"))
        .anySatisfy(keyword -> assertThat(keyword.asText()).isEqualTo("promo"));
    assertThat(registeredGames.get(2))
        .isEqualTo(
            objectMapper.readTree(
                """
                {"id":"pokemon_jp","display_name":"Pokémon (JP)","external_source":"tcgplayer","language":"ja","scanning_enabled":true,"csv_import_enabled":false,"sifting_enabled":false,"default_finish_id":"normal","finishes":[{"id":"normal","display_name":"Normal"},{"id":"holofoil","display_name":"Holofoil"}],"scan_review_image_regions":[{"id":"set_and_number","display_name":"Set and number","x":0.0,"y":0.85,"width":0.5,"height":0.15},{"id":"artwork_stamps_left","display_name":"Left artwork stamps","x":0.0,"y":0.3,"width":0.48,"height":0.28},{"id":"artwork_stamps_right","display_name":"Right artwork stamps","x":0.52,"y":0.3,"width":0.48,"height":0.28},{"id":"lower_right_stamp_and_foil","display_name":"Lower-right stamp and foil","x":0.42,"y":0.54,"width":0.58,"height":0.35}],"scan_confirmation_name_keywords":["poke ball","master ball","friend ball","love ball","dusk ball","quick ball","energy symbol pattern","team rocket pattern","terastal pattern","promo","stamp","mirror holo","mirror foil","reverse holofoil","peelable ditto","no rarity symbol"],"scan_confirmation_set_keywords":["promo","battle academy","world championships yokohama deck","deck","starter","trainer box","tcg classic"]}
                """));

    assertThat(registeredGames.get(3))
        .isEqualTo(
            objectMapper.readTree(
                """
                {"id":"pokemon_cn","display_name":"Pokémon (CN)","external_source":"fetchtcg","language":"zh-Hans","scanning_enabled":true,"csv_import_enabled":false,"sifting_enabled":false,"default_finish_id":"normal","finishes":[{"id":"normal","display_name":"Normal"},{"id":"holofoil","display_name":"Holofoil"}],"scan_review_image_regions":[{"id":"set_and_number","display_name":"Set and number","x":0.0,"y":0.85,"width":0.5,"height":0.15},{"id":"artwork_stamps_left","display_name":"Left artwork stamps","x":0.0,"y":0.3,"width":0.48,"height":0.28},{"id":"artwork_stamps_right","display_name":"Right artwork stamps","x":0.52,"y":0.3,"width":0.48,"height":0.28},{"id":"lower_right_stamp_and_foil","display_name":"Lower-right stamp and foil","x":0.42,"y":0.54,"width":0.58,"height":0.35}],"scan_confirmation_name_keywords":[],"scan_confirmation_set_keywords":[]}
                """));

    // arrange / act - create and read a sift
    var siftUser = "sift-route-e2e";
    var siftCsv =
        "Name,Set code,Set name,Collector number,Foil,Quantity,Scryfall ID,Purchase price,Purchase"
            + " price currency\n"
            + "Test Hit,DOM,Dominaria,1,Normal,1,"
            + HIT_SCRYFALL_ID
            + ",10.00,USD\n"
            + "Test Card B,DOM,Dominaria,169,Normal,1,"
            + SCRYFALL_ID
            + ",0.25,USD\n";
    var createSiftResponse =
        sendCsvAsUser(
            "/sifts?operation_id=route-e2e&game=mtg&filename=sift.csv&price_threshold=0.25",
            siftCsv,
            siftUser);
    assertThat(createSiftResponse.statusCode()).isEqualTo(201);
    var siftId = objectMapper.readTree(createSiftResponse.body()).get("sift_id").asText();
    var siftsResponse = sendAsUser("GET", "/sifts?limit=10", "", siftUser);
    var siftDetailResponse = sendAsUser("GET", "/sifts/" + siftId, "", siftUser);

    // assert
    assertThat(siftsResponse.statusCode()).isEqualTo(200);
    var sifts = objectMapper.readTree(siftsResponse.body()).get("sifts");
    assertThat(sifts).hasSize(1);
    assertThat(sifts.get(0).get("sift_id").asText()).isEqualTo(siftId);
    assertThat(siftDetailResponse.statusCode()).isEqualTo(200);
    var siftDetails = objectMapper.readTree(siftDetailResponse.body());
    assertThat(siftDetails.get("filename").asText()).isEqualTo("sift.csv");
    assertThat(siftDetails.get("row_count").asInt()).isEqualTo(2);
    assertThat(siftDetails.get("price_threshold").asText()).isEqualTo("0.25");
    assertThat(siftDetails.get("rows")).hasSize(2);
    assertThat(siftDetails.get("rows").get(0).get("name").asText()).isEqualTo("Test Card B");
    assertThat(siftDetails.get("rows").get(0).get("purchase_price").asText()).isEqualTo("0.25");
    assertThat(siftDetails.get("rows").get(0).get("image_urls").get("normal").asText())
        .contains(SCRYFALL_ID);
    assertThat(siftDetails.get("rows").get(1).get("name").asText()).isEqualTo("Test Hit");

    // arrange / act - create and read a scan through the existing scan routes
    var scanUser = "scan-read-e2e";
    var createScanResponse =
        sendAsUser(
            "POST",
            "/scans",
            """
            {"game":"mtg","condition":"NM","finish":"normal","files":[{"filename":"001.jpg","size_bytes":5}]}
            """,
            scanUser);
    assertThat(createScanResponse.statusCode()).isEqualTo(201);
    var scanId = objectMapper.readTree(createScanResponse.body()).get("scan_id").asText();
    var scansResponse = sendAsUser("GET", "/scans", "", scanUser);
    var scanDetailResponse = sendAsUser("GET", "/scans/" + scanId, "", scanUser);

    // assert
    assertThat(scansResponse.statusCode()).isEqualTo(200);
    var scans = objectMapper.readTree(scansResponse.body()).get("scans");
    assertThat(scans).hasSize(1);
    assertThat(scans.get(0).get("scan_id").asText()).isEqualTo(scanId);
    assertThat(scanDetailResponse.statusCode()).isEqualTo(200);
    var scanDetail = objectMapper.readTree(scanDetailResponse.body());
    assertThat(scanDetail.get("scan_id").asText()).isEqualTo(scanId);
    assertThat(scanDetail.get("rows")).hasSize(1);
    assertThat(scanDetail.get("rows").get(0).has("upload_url")).isFalse();

    var alternativesResponse =
        get("/catalog/cards/" + SCRYFALL_ID + "/alternatives?game=mtg&finish=foil");
    assertThat(alternativesResponse.statusCode()).isEqualTo(200);
    var alternatives = objectMapper.readTree(alternativesResponse.body()).get("cards");
    assertThat(alternatives).hasSize(2);
    assertThat(alternatives.get(0).get("external_id").asText()).isEqualTo(SCRYFALL_ID);

    var searchResponse = get("/catalog/cards?game=mtg&query=Lightning%20Bolt&finish=normal");
    assertThat(searchResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(searchResponse.body()).get("cards")).hasSize(2);

    // arrange - save credentials through the FetchTCG endpoint
    var inventoryCredentialsResponse =
        put("/fetchtcg/credentials", "{\"refresh_token\":\"fake-token\"}");
    assertThat(inventoryCredentialsResponse.statusCode()).isEqualTo(200);

    // arrange - set a custom floor for this import's appraisal
    var pricingResponse = patch("/pricing", "{\"price_floor\":5.00}");
    assertThat(pricingResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(pricingResponse.body()).get("price_floor").asText())
        .isEqualTo("5.00");

    // act - upload csv (two hit copies + one cheap card)
    var importResponse =
        sendCsvAsUser(
            "/imports?operation_id=e2e-main&game=mtg&filename=test.csv", CSV_BODY, "jordan");
    assertThat(importResponse.statusCode()).isEqualTo(200);
    var importBody = objectMapper.readTree(importResponse.body());
    var importId = importBody.get("import_id").asText();

    // act - poll until appraisal completes
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/imports/" + importId);
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              var body = objectMapper.readTree(pollResponse.body());
              assertThat(body.get("status").asText()).isEqualTo("review");
            });

    var appraisedRows = objectMapper.readTree(get("/imports/" + importId).body()).get("rows");
    var ownListingAdjustedRow =
        StreamSupport.stream(appraisedRows.spliterator(), false)
            .filter(row -> row.path("market_price").asText().equals("60.00"))
            .findFirst()
            .orElseThrow();
    assertThat(ownListingAdjustedRow.get("decision").asText()).isEqualTo("keep");
    assertThat(ownListingAdjustedRow.get("suggested_price").asText()).isEqualTo("54.00");
    var floorClampedRow =
        StreamSupport.stream(appraisedRows.spliterator(), false)
            .filter(row -> row.path("market_price").asText().equals("1.50"))
            .findFirst()
            .orElseThrow();
    assertThat(floorClampedRow.get("suggested_price").asText()).isEqualTo("5.00");

    // act - update cheap row 1 condition from NM to LP, then delete it
    var updateRowResponse = put("/imports/" + importId + "/rows/1", "{\"condition\":\"LP\"}");
    assertThat(updateRowResponse.statusCode()).isEqualTo(200);
    assertThat(updateRowResponse.body()).isEqualTo("{}");
    var updatedRows = objectMapper.readTree(get("/imports/" + importId).body()).get("rows");
    assertThat(updatedRows.get(0).get("condition").asText()).isEqualTo("LP");

    var deleteRowResponse = delete("/imports/" + importId + "/rows/1");
    assertThat(deleteRowResponse.statusCode()).isEqualTo(200);

    // assert - two hit rows remain, both flagged for photos
    var importDetail = get("/imports/" + importId);
    assertThat(importDetail.statusCode()).isEqualTo(200);
    var importDetailBody = objectMapper.readTree(importDetail.body());
    assertThat(importDetailBody.get("status").asText()).isEqualTo("review");
    var rows = importDetailBody.get("rows");
    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).get("decision").asText()).isEqualTo("keep");
    assertThat(rows.get(0).get("needs_photos").asBoolean()).isTrue();
    assertThat(rows.get(1).get("decision").asText()).isEqualTo("keep");
    assertThat(rows.get(1).get("needs_photos").asBoolean()).isTrue();
    var firstHitPosition = rows.get(0).get("position").asInt();
    var secondHitPosition = rows.get(1).get("position").asInt();

    // act - confirm is blocked while flagged rows are photo-less
    var gatedConfirm = post("/imports/" + importId + "/confirm");
    assertThat(gatedConfirm.statusCode()).isEqualTo(409);
    assertThat(objectMapper.readTree(gatedConfirm.body()).get("message").asText())
        .isEqualTo("2 rows need photos before confirm");

    // act - photograph each remaining hit row separately
    assertThat(
            postJpeg("/imports/" + importId + "/rows/" + firstHitPosition + "/photos", FRONT_JPEG)
                .statusCode())
        .isEqualTo(200);
    assertThat(
            postJpeg("/imports/" + importId + "/rows/" + firstHitPosition + "/photos", BACK_JPEG)
                .statusCode())
        .isEqualTo(200);
    assertThat(
            postJpeg(
                    "/imports/" + importId + "/rows/" + secondHitPosition + "/photos",
                    UNIT_TWO_JPEG)
                .statusCode())
        .isEqualTo(200);

    var photographedImport = get("/imports/" + importId);
    assertThat(photographedImport.statusCode()).isEqualTo(200);
    var photographedRows = objectMapper.readTree(photographedImport.body()).get("rows");
    assertThat(photographedRows.get(0).get("needs_photos").asBoolean()).isFalse();
    assertThat(photographedRows.get(0).get("photos")).hasSize(2);
    assertThat(photographedRows.get(0).get("photos").get(0).asText()).isNotBlank();
    assertThat(photographedRows.get(1).get("needs_photos").asBoolean()).isFalse();
    assertThat(photographedRows.get(1).get("photos")).hasSize(1);
    assertThat(photographedRows.get(1).get("photos").get(0).asText()).isNotBlank();

    // act - look up uploaded photos
    var photoLookupResponse =
        get(
            "/photos?photo_ids="
                + URLEncoder.encode(
                    photographedRows.get(0).get("photos").get(0).asText(), StandardCharsets.UTF_8)
                + "&photo_ids="
                + URLEncoder.encode(
                    photographedRows.get(0).get("photos").get(1).asText(), StandardCharsets.UTF_8));

    // assert
    assertThat(photoLookupResponse.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(photoLookupResponse.body()).get("photos")).hasSize(2);

    // act - confirm import
    var confirmResponse = post("/imports/" + importId + "/confirm");
    assertThat(confirmResponse.statusCode()).isEqualTo(202);
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/imports/" + importId);
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              assertThat(objectMapper.readTree(pollResponse.body()).get("status").asText())
                  .isEqualTo("confirmed");
            });
    var confirmedImport = objectMapper.readTree(get("/imports/" + importId).body());
    assertThat(confirmedImport.get("unit_count").asInt()).isEqualTo(2);
    assertThat(confirmedImport.get("placement_instructions")).hasSize(1);

    // assert - one sku with both units carrying photos
    var skusResponse = get("/skus?game=mtg");
    assertThat(skusResponse.statusCode()).isEqualTo(200);
    var skusBody = objectMapper.readTree(skusResponse.body());
    assertThat(skusBody.get("skus")).hasSize(1);

    var skuResponse = get("/skus/" + URLEncoder.encode(HIT_SKU_ID, StandardCharsets.UTF_8));
    assertThat(skuResponse.statusCode()).isEqualTo(200);
    var skuBody = objectMapper.readTree(skuResponse.body());
    assertThat(skuBody.get("sku").get("sku_id").asText()).isEqualTo(HIT_SKU_ID);
    assertThat(skuBody.get("image_urls").get("normal").asText()).contains(HIT_SCRYFALL_ID);
    var unitResponse =
        get("/skus/" + URLEncoder.encode(HIT_SKU_ID, StandardCharsets.UTF_8) + "/units");
    var unitBody = objectMapper.readTree(unitResponse.body());
    assertThat(unitBody.get("units")).hasSize(2);
    assertThat(unitBody.get("units").get(0).get("photos")).hasSize(2);
    assertThat(unitBody.get("units").get(1).get("photos")).hasSize(1);

    // act - publish run 1: stub returns empty offers, listing phase creates listings
    triggerPublishAndWait();

    var firstListing = getStubListing();
    assertThat(firstListing.get("listedPrice").decimalValue()).isEqualByComparingTo("54.00");
    assertThat(firstListing.get("frontImage").asText()).isEqualTo(STUB_IMAGE_1);
    assertThat(firstListing.get("additionalImages")).hasSize(1);
    assertThat(firstListing.get("additionalImages").get(0).get("url").asText())
        .isEqualTo(STUB_IMAGE_2);
    await()
        .atMost(Duration.ofSeconds(30))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var response = get("/publish");
              assertThat(response.statusCode()).isEqualTo(200);
              assertThat(objectMapper.readTree(response.body()).get("pending_sku_count").asInt())
                  .isZero();
            });

    // Arrange - establish a report baseline before repricing.
    triggerReportAndWait();
    var reportBeforeReprice = get("/reports");
    assertThat(reportBeforeReprice.statusCode()).isEqualTo(200);

    // act - raise the floor and reprice the confirmed, in-stock inventory
    var updatedFloor = patch("/pricing", "{\"price_floor\":55.00}");
    assertThat(updatedFloor.statusCode()).isEqualTo(200);
    var repriceResponse = post("/pricing/reprice");
    assertThat(repriceResponse.statusCode()).isEqualTo(202);
    await()
        .atMost(Duration.ofSeconds(120))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var response = get("/pricing/reprice");
              assertThat(response.statusCode()).isEqualTo(200);
              var body = objectMapper.readTree(response.body());
              assertThat(body.get("status").asText()).isIn("succeeded", "failed");
            });
    var repriceBody = objectMapper.readTree(get("/pricing/reprice").body());
    assertThat(repriceBody.get("status").asText()).isEqualTo("succeeded");
    assertThat(repriceBody.get("processed_sku_count").asInt()).isEqualTo(1);
    var repricedSku =
        objectMapper.readTree(
            get("/skus/" + URLEncoder.encode(HIT_SKU_ID, StandardCharsets.UTF_8)).body());
    assertThat(repricedSku.get("sku").get("sku_id").asText()).isEqualTo(HIT_SKU_ID);

    var pendingPublish = get("/publish");
    assertThat(pendingPublish.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(pendingPublish.body()).get("pending_sku_count").asInt())
        .isEqualTo(1);
    var reportAfterReprice = get("/reports");
    assertThat(reportAfterReprice.statusCode()).isEqualTo(200);

    // act - publish run 2: publish the repriced price and stub returns offer with listing 900001,
    // order created directly as
    // to_pick; reserved first unit so listing swaps to the next unit's photos
    triggerPublishAndWait();

    // act - list orders
    assertThat(getStubListing().get("listedPrice").decimalValue()).isEqualByComparingTo("55.00");
    var ordersResponse = get("/orders");
    assertThat(ordersResponse.statusCode()).isEqualTo(200);
    var ordersBody = objectMapper.readTree(ordersResponse.body());
    assertThat(ordersBody.get("orders")).hasSize(1);
    assertThat(ordersBody.get("orders").get(0).get("order_id").asText()).isEqualTo("99001");
    assertThat(ordersBody.get("orders").get(0).get("state").asText()).isEqualTo("to_pick");
    assertThat(ordersBody.get("orders").get(0).get("items_total_price").asText()).isEqualTo("1.50");
    assertThat(ordersBody.get("orders").get(0).get("listed_total_price").asText())
        .isEqualTo("2.00");

    // act - get order detail (pull sheet)
    var orderDetailResponse = get("/orders/99001");
    assertThat(orderDetailResponse.statusCode()).isEqualTo(200);
    var orderDetailBody = objectMapper.readTree(orderDetailResponse.body());
    assertThat(orderDetailBody.get("order_id").asText()).isEqualTo("99001");
    assertThat(orderDetailBody.get("units").get(0).get("image_urls").get("small").asText())
        .contains(HIT_SCRYFALL_ID);
    assertThat(orderDetailBody.get("state").asText()).isEqualTo("to_pick");
    assertThat(orderDetailBody.get("delivery_mode").asText()).isEqualTo("DELIVERY");
    assertThat(orderDetailBody.get("buyer_name").asText()).isEqualTo("Chris Andrew (generic)");
    assertThat(orderDetailBody.get("postage_option").asText()).isEqualTo("Economy Tracked");
    var buyerAddress = orderDetailBody.get("buyer_address");
    assertThat(buyerAddress.get("line1").asText()).isEqualTo("32 Abercrombie Street");
    assertThat(buyerAddress.get("suburb").asText()).isEqualTo("Howick");
    assertThat(buyerAddress.get("city").asText()).isEqualTo("Auckland");
    assertThat(buyerAddress.get("post_code").asText()).isEqualTo("2014");
    assertThat(buyerAddress.get("country").asText()).isEqualTo("NZ");
    assertThat(orderDetailBody.get("items_total_price").asText()).isEqualTo("1.50");
    assertThat(orderDetailBody.get("listed_total_price").asText()).isEqualTo("2.00");
    var orderLines = orderDetailBody.get("lines");
    assertThat(orderLines).hasSize(1);
    assertThat(orderLines.get(0).get("quantity").asInt()).isEqualTo(1);
    assertThat(orderLines.get(0).get("price").asText()).isEqualTo("1.50");
    assertThat(orderLines.get(0).get("listed_price").asText()).isEqualTo("2.00");
    var orderUnits = orderDetailBody.get("units");
    assertThat(orderUnits).hasSize(1);
    assertThat(orderUnits.get(0).get("sequence_number").asInt()).isZero();
    assertThat(orderUnits.get(0).get("location").asText()).isEqualTo("A0-0");
    assertThat(orderUnits.get(0).get("current_location").asText()).isEqualTo("A0-0");
    assertThat(orderUnits.get(0).get("price").asText()).isEqualTo("1.50");
    assertThat(orderUnits.get(0).get("previous_card").isNull()).isTrue();
    assertThat(orderUnits.get(0).get("next_card").get("name").asText()).isEqualTo("Test Hit");

    var swappedListing = getStubListing();
    assertThat(swappedListing.get("frontImage").asText()).isEqualTo(STUB_IMAGE_3);
    assertThat(swappedListing.get("additionalImages")).isEmpty();

    // act - confirm pull
    var confirmOrderResponse = post("/orders/99001/confirm");
    assertThat(confirmOrderResponse.statusCode()).isEqualTo(202);
    assertThat(confirmOrderResponse.body()).isEqualTo("{}");

    // assert - wait for the Orders fulfillment worker to finish
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/orders/99001");
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              assertThat(objectMapper.readTree(pollResponse.body()).get("state").asText())
                  .isEqualTo("fulfilled");
            });

    // assert - verify the order is fulfilled
    var finalOrdersResponse = get("/orders");
    assertThat(finalOrdersResponse.statusCode()).isEqualTo(200);
    var finalOrdersBody = objectMapper.readTree(finalOrdersResponse.body());
    assertThat(finalOrdersBody.get("orders").get(0).get("state").asText()).isEqualTo("fulfilled");

    // act - trigger report generation and wait for completion
    triggerReportAndWait();

    // assert - verify the complete report shape
    var reportResponse = get("/reports");
    assertThat(reportResponse.statusCode()).isEqualTo(200);
    var reportBody = objectMapper.readTree(reportResponse.body());

    // assert - report generation
    assertThat(reportBody.get("generated_at").asLong()).isGreaterThan(0);

    // assert - generation status
    var generation = reportBody.get("generation");
    assertThat(generation.get("status").asText()).isEqualTo("succeeded");
    assertThat(generation.get("started_at").asLong()).isGreaterThan(0);
    assertThat(generation.get("finished_at").asLong()).isGreaterThan(0);

    // assert - report totals
    var report = reportBody.get("report");
    assertThat(report).isNotNull();
    var totals = report.get("totals");
    assertThat(totals).isNotNull();
    assertThat(totals.get("inventory_value")).isNotNull();
    assertThat(totals.get("in_stock_units").asInt()).isGreaterThanOrEqualTo(0);
    assertThat(totals.get("sku_count").asInt()).isGreaterThan(0);
    assertThat(totals.get("reserved_units").asInt()).isGreaterThanOrEqualTo(0);
    assertThat(totals.get("sold_units").asInt()).isGreaterThanOrEqualTo(0);
    assertThat(totals.get("revenue_to_date")).isNotNull();
    assertThat(totals.get("unpriced_units").asInt()).isGreaterThanOrEqualTo(0);

    // assert - magic breakdown
    var magicReport = report.get("games").get(0);
    assertThat(magicReport.get("game").asText()).isEqualTo("mtg");
    var pokemonReport = report.get("games").get(1);
    assertThat(pokemonReport.get("game").asText()).isEqualTo("pokemon");

    // assert - top sets
    var topSets = magicReport.get("top_sets");
    assertThat(topSets).isNotNull();
    assertThat(topSets.isArray()).isTrue();
    assertThat(topSets).isNotEmpty();
    for (var entry : topSets) {
      assertThat(entry.get("set_code").asText()).isNotEmpty();
      assertThat(entry.get("set_name").asText()).isNotEmpty();
      assertThat(entry.get("in_stock_units").asInt()).isGreaterThanOrEqualTo(0);
    }

    // assert - price buckets (always exactly 6 entries)
    var priceBuckets = magicReport.get("price_buckets");
    assertThat(priceBuckets).isNotNull();
    assertThat(priceBuckets).hasSize(6);
    for (var bucket : priceBuckets) {
      assertThat(bucket.get("label").asText()).isNotEmpty();
      assertThat(bucket.get("in_stock_units").asInt()).isGreaterThanOrEqualTo(0);
    }

    // assert - top hits
    var topHits = magicReport.get("top_hits");
    assertThat(topHits).isNotNull();
    assertThat(topHits.isArray()).isTrue();
    assertThat(topHits).isNotEmpty();
    for (var entry : topHits) {
      assertThat(entry.get("sku_id").asText()).isNotEmpty();
      assertThat(entry.get("name").asText()).isNotEmpty();
      assertThat(entry.get("set_code").asText()).isNotEmpty();
      assertThat(entry.get("collector_number").asText()).isNotEmpty();
      assertThat(entry.get("finish").asText()).isNotEmpty();
      assertThat(entry.get("condition").asText()).isNotEmpty();
      assertThat(entry.get("price").asText()).isNotEmpty();
      assertThat(entry.get("in_stock_units").asInt()).isGreaterThan(0);
    }

    // assert - aging bands (always exactly 4 entries)
    var agingBands = magicReport.get("aging_bands");
    assertThat(agingBands).isNotNull();
    assertThat(agingBands).hasSize(4);
    for (var band : agingBands) {
      assertThat(band.get("label").asText()).isNotEmpty();
      assertThat(band.get("in_stock_units").asInt()).isGreaterThanOrEqualTo(0);
    }

    // assert - revenue by month (paid order exists from the flow)
    var revenueByMonth = report.get("revenue_by_month");
    assertThat(revenueByMonth).isNotNull();
    assertThat(revenueByMonth.isArray()).isTrue();
    assertThat(revenueByMonth).isNotEmpty();
    for (var entry : revenueByMonth) {
      assertThat(entry.get("month").asText()).matches("\\d{4}-\\d{2}");
      assertThat(entry.get("revenue").asText()).isNotEmpty();
      assertThat(entry.get("order_count").asInt()).isGreaterThan(0);
    }

    // assert - intake vs sales by week (intake happened during imports)
    var intakeVsSales = report.get("intake_vs_sales_by_week");
    assertThat(intakeVsSales).isNotNull();
    assertThat(intakeVsSales.isArray()).isTrue();
    assertThat(intakeVsSales).isNotEmpty();
    for (var entry : intakeVsSales) {
      assertThat(entry.get("week_start").asText()).matches("\\d{4}-\\d{2}-\\d{2}");
      assertThat(entry.get("added_units").asInt()).isGreaterThanOrEqualTo(0);
      assertThat(entry.get("sold_units").asInt()).isGreaterThanOrEqualTo(0);
    }

    // act - upload a cheap csv to create a new audit entry via confirm
    assertThat(patch("/pricing", "{\"price_floor\":0.25}").statusCode()).isEqualTo(200);
    var importResponse2 =
        sendCsvAsUser(
            "/imports?operation_id=e2e-cheap&game=mtg&filename=test2.csv",
            CHEAP_CSV_BODY,
            "jordan");
    assertThat(importResponse2.statusCode()).isEqualTo(200);
    var importBody2 = objectMapper.readTree(importResponse2.body());
    var importId2 = importBody2.get("import_id").asText();

    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/imports/" + importId2);
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              var body = objectMapper.readTree(pollResponse.body());
              assertThat(body.get("status").asText()).isEqualTo("review");
            });

    var confirmResponse2 = post("/imports/" + importId2 + "/confirm");
    assertThat(confirmResponse2.statusCode()).isEqualTo(202);
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/imports/" + importId2);
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              assertThat(objectMapper.readTree(pollResponse.body()).get("status").asText())
                  .isEqualTo("confirmed");
            });
  }

  private HttpResponse<String> get(String path) throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .GET()
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> sendAsUser(String method, String path, String body, String user)
      throws IOException, InterruptedException {
    var authorization =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":password").getBytes(StandardCharsets.UTF_8));
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", authorization)
            .header("Content-Type", "application/json")
            .method(method, HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> sendCsvAsUser(String path, String body, String user)
      throws IOException, InterruptedException {
    var authorization =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":password").getBytes(StandardCharsets.UTF_8));
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", authorization)
            .header("Content-Type", "text/csv")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> post(String path) throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(""))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> postJpeg(String path, byte[] jpeg)
      throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .header("content-type", "image/jpeg")
            .POST(HttpRequest.BodyPublishers.ofByteArray(jpeg))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> put(String path, String body)
      throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> patch(String path, String body)
      throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .header("Content-Type", "application/json")
            .method("PATCH", HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private void triggerPublishAndWait() throws IOException, InterruptedException {
    var response = post("/publish");
    assertThat(response.statusCode()).isEqualTo(202);

    await()
        .atMost(Duration.ofSeconds(120))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/publish");
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              var body = objectMapper.readTree(pollResponse.body());
              assertThat(body.get("status").asText()).isEqualTo("succeeded");
            });

    var result = get("/publish");
    var resultBody = objectMapper.readTree(result.body());
    assertThat(resultBody.get("status").asText()).isEqualTo("succeeded");
  }

  private void triggerReportAndWait() throws IOException, InterruptedException {
    var response = post("/reports");
    assertThat(response.statusCode()).isEqualTo(202);

    await()
        .atMost(Duration.ofSeconds(120))
        .pollInterval(Duration.ofSeconds(1))
        .untilAsserted(
            () -> {
              var pollResponse = get("/reports");
              assertThat(pollResponse.statusCode()).isEqualTo(200);
              var body = objectMapper.readTree(pollResponse.body());
              assertThat(body.get("generation").get("status").asText()).isIn("succeeded", "failed");
            });

    var result = get("/reports");
    var resultBody = objectMapper.readTree(result.body());
    assertThat(resultBody.get("generation").get("status").asText()).isEqualTo("succeeded");
  }

  private HttpResponse<String> delete(String path) throws IOException, InterruptedException {
    return httpClient.send(
        HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + path))
            .header("Authorization", AUTH_HEADER)
            .DELETE()
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  @SuppressWarnings("HttpUrlsUsage")
  private JsonNode getStubListing() throws IOException, InterruptedException {
    var stubUrl =
        URI.create(
            "http://"
                + fetchTcgStubContainer.getHost()
                + ":"
                + fetchTcgStubContainer.getMappedPort(8080)
                + "/v1/manage-listings");
    var response =
        httpClient.send(
            HttpRequest.newBuilder().uri(stubUrl).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).isEqualTo(200);
    var content = objectMapper.readTree(response.body()).get("content");
    assertThat(content).hasSize(1);
    return content.get(0);
  }
}
