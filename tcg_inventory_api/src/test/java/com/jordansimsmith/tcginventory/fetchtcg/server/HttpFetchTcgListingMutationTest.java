package com.jordansimsmith.tcginventory.fetchtcg.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.tcginventory.fetchtcg.client.UpdateListingRequest;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLSession;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@NullMarked
public class HttpFetchTcgListingMutationTest {
  @Test
  void updateListingShouldSendProviderPayloadAndReturnListingState()
      throws IOException, InterruptedException, ServiceException {
    // arrange
    var httpClient = mock(HttpClient.class);
    var response = response(200, "{\"listingId\":975737,\"remainingQuantity\":2}");
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response);
    var pacerCalls = new AtomicInteger();
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"),
            httpClient,
            new ObjectMapper(),
            pacerCalls::incrementAndGet);
    var request =
        new UpdateListingRequest(
            "mtg_218_c_kld_normal",
            "raw-nm",
            2,
            new BigDecimal("1.50"),
            "front.jpg",
            List.of("back.jpg"));

    // act
    var result = client.updateListing("private-bearer", request);

    // assert
    assertThat(result.listingId()).isEqualTo(975737);
    assertThat(result.remainingQuantity()).isEqualTo(2);
    assertThat(pacerCalls.get()).isEqualTo(1);
    var requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
    verify(httpClient).send(requestCaptor.capture(), eq(HttpResponse.BodyHandlers.ofString()));
    var httpRequest = requestCaptor.getValue();
    assertThat(httpRequest.uri())
        .isEqualTo(URI.create("https://api.fetchtcg.example/v2/private/manage-listings"));
    assertThat(httpRequest.method()).isEqualTo("POST");
    assertThat(httpRequest.headers().firstValue("Authorization")).hasValue("Bearer private-bearer");
    assertThat(httpRequest.headers().firstValue("Accept")).hasValue("application/json");
    assertThat(httpRequest.headers().firstValue("Content-Type")).hasValue("application/json");
    var body = new ObjectMapper().readTree(requestBody(httpRequest));
    assertThat(body.get("cardId").asText()).isEqualTo("mtg_218_c_kld_normal");
    assertThat(body.get("condition").asText()).isEqualTo("raw-nm");
    assertThat(body.get("listedPrice").decimalValue()).isEqualByComparingTo("1.50");
    assertThat(body.get("listedCurrency").asText()).isEqualTo("NZD");
    assertThat(body.get("matchPriceEnabled").asBoolean()).isFalse();
    assertThat(body.get("quantity").asInt()).isEqualTo(2);
    assertThat(body.get("details").asText()).isEmpty();
    assertThat(body.get("additionalImages").get(0).get("label").isNull()).isTrue();
    assertThat(body.get("additionalImages").get(0).get("url").asText()).isEqualTo("back.jpg");
  }

  @Test
  void createListingImageShouldSendExactMultipartFileAndReturnImageUrl()
      throws IOException, InterruptedException, ServiceException {
    // arrange
    var httpClient = mock(HttpClient.class);
    var imageUrl = "https://listing-img.fetchtcg.example/acct/image.jpg";
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(200, "{\"imageUrl\":\"" + imageUrl + "\",\"ignored\":true}"));
    var pacerCalls = new AtomicInteger();
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"),
            httpClient,
            new ObjectMapper(),
            pacerCalls::incrementAndGet);
    var imageBytes = new byte[] {(byte) 0xff, 0x00, 0x41, (byte) 0xd9};

    // act
    var result = client.createListingImage("private-bearer", imageBytes, "photo-front.jpg");

    // assert
    assertThat(result).isEqualTo(imageUrl);
    assertThat(pacerCalls.get()).isEqualTo(1);
    var requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
    verify(httpClient).send(requestCaptor.capture(), eq(HttpResponse.BodyHandlers.ofString()));
    var request = requestCaptor.getValue();
    assertThat(request.uri())
        .isEqualTo(
            URI.create(
                "https://api.fetchtcg.example/v2/private/manage-listings/uploadListingImage"));
    assertThat(request.method()).isEqualTo("POST");
    assertThat(request.headers().firstValue("Authorization")).hasValue("Bearer private-bearer");
    assertThat(request.headers().firstValue("Accept")).hasValue("application/json");
    assertThat(request.headers().firstValue("User-Agent"))
        .hasValueSatisfying(value -> assertThat(value).startsWith("Mozilla/5.0"));
    var contentType = request.headers().firstValue("Content-Type").orElseThrow();
    assertThat(contentType).startsWith("multipart/form-data; boundary=");
    var boundary = contentType.substring("multipart/form-data; boundary=".length());
    assertThat(boundary).isNotBlank();
    var body = requestBodyBytes(request);
    var bodyText = new String(body, StandardCharsets.ISO_8859_1);
    var fileHeader =
        ("--"
                + boundary
                + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"photo-front.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n")
            .getBytes(StandardCharsets.ISO_8859_1);
    assertThat(bodyText)
        .contains("Content-Disposition: form-data; name=\"file\"; filename=\"photo-front.jpg\"");
    assertThat(Arrays.copyOfRange(body, fileHeader.length, fileHeader.length + imageBytes.length))
        .containsExactly(imageBytes);
    assertThat(bodyText).endsWith("\r\n--" + boundary + "--\r\n");
  }

  @Test
  void createListingImageShouldFailOnFirstServerError() throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(503, "private response"));
    var pacerCalls = new AtomicInteger();
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"),
            httpClient,
            new ObjectMapper(),
            pacerCalls::incrementAndGet);

    // act / assert
    assertThatThrownBy(() -> client.createListingImage("bearer", new byte[] {1}, "photo.jpg"))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG image upload is temporarily unavailable");

    verify(httpClient).send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString()));
    assertThat(pacerCalls.get()).isEqualTo(1);
  }

  @Test
  void createListingImageShouldHideMalformedResponseBody()
      throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(200, "private-image-response"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act / assert
    assertThatThrownBy(() -> client.createListingImage("bearer", new byte[] {1}, "photo.jpg"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("FetchTCG returned a malformed image upload response")
        .hasNoCause()
        .hasMessageNotContaining("private-image-response");
  }

  @Test
  void createListingImageShouldRequireProviderUrl() throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(200, "{\"imageUrl\":\" \"}"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act / assert
    assertThatThrownBy(() -> client.createListingImage("bearer", new byte[] {1}, "photo.jpg"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("FetchTCG image upload response did not include an image URL");
  }

  @Test
  void updateListingShouldFailOnFirstServerError() throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(502, "internal"));
    var pacerCalls = new AtomicInteger();
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"),
            httpClient,
            new ObjectMapper(),
            pacerCalls::incrementAndGet);

    var request = new UpdateListingRequest("card", "raw-nm", 1, BigDecimal.ONE, null, null);

    // act / assert
    assertThatThrownBy(() -> client.updateListing("bearer", request))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG listing update is temporarily unavailable");

    verify(httpClient).send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString()));
    assertThat(pacerCalls.get()).isEqualTo(1);
  }

  @Test
  void updateListingShouldFailVisiblyOnMalformedResponseWithoutProviderBody()
      throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(200, "provider-secret-body"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act / assert
    assertThatThrownBy(
            () ->
                client.updateListing(
                    "bearer",
                    new UpdateListingRequest("card", "raw-nm", 1, BigDecimal.ONE, null, null)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("FetchTCG returned a malformed listing update response")
        .hasNoCause();
  }

  @Test
  void deleteListingShouldTreatMissingListingAsSuccess()
      throws IOException, InterruptedException, ServiceException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(404, "provider-secret-body"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act
    client.deleteListing("private-bearer", 975737);

    // assert
    var requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
    verify(httpClient).send(requestCaptor.capture(), eq(HttpResponse.BodyHandlers.ofString()));
    assertThat(requestCaptor.getValue().uri())
        .isEqualTo(URI.create("https://api.fetchtcg.example/v1/manage-listings/975737"));
    assertThat(requestCaptor.getValue().method()).isEqualTo("DELETE");
    assertThat(requestCaptor.getValue().headers().firstValue("Authorization"))
        .hasValue("Bearer private-bearer");
  }

  @Test
  void deleteListingShouldFailOnFirstServerError() throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(500, "internal"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act / assert
    assertThatThrownBy(() -> client.deleteListing("bearer", 975737))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessage("FetchTCG listing deletion is temporarily unavailable");

    verify(httpClient).send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString()));
  }

  @Test
  void updateListingShouldPreserveNotFoundResponse() throws IOException, InterruptedException {
    // arrange
    var httpClient = mock(HttpClient.class);
    when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
        .thenReturn(response(404, "provider-secret-body"));
    var client =
        new HttpFetchTcgClient(
            URI.create("https://api.fetchtcg.example"), httpClient, new ObjectMapper(), () -> {});

    // act / assert
    assertThatThrownBy(
            () ->
                client.updateListing(
                    "bearer",
                    new UpdateListingRequest("card", "raw-nm", 1, BigDecimal.ONE, null, null)))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("FetchTCG listing update returned 404");
  }

  private static HttpResponse<String> response(int statusCode, String body) {
    return new HttpResponse<>() {
      @Override
      public int statusCode() {
        return statusCode;
      }

      @Override
      public HttpRequest request() {
        return HttpRequest.newBuilder().uri(URI.create("https://api.fetchtcg.example")).build();
      }

      @Override
      public Optional<HttpResponse<String>> previousResponse() {
        return Optional.empty();
      }

      @Override
      public HttpHeaders headers() {
        return HttpHeaders.of(Map.of(), (name, value) -> true);
      }

      @Override
      public String body() {
        return body;
      }

      @Override
      public Optional<SSLSession> sslSession() {
        return Optional.empty();
      }

      @Override
      public URI uri() {
        return URI.create("https://api.fetchtcg.example");
      }

      @Override
      public HttpClient.Version version() {
        return HttpClient.Version.HTTP_1_1;
      }
    };
  }

  private static String requestBody(HttpRequest request) {
    return new String(requestBodyBytes(request), StandardCharsets.UTF_8);
  }

  private static byte[] requestBodyBytes(HttpRequest request) {
    var publisher = request.bodyPublisher().orElseThrow();
    var subscriber = HttpResponse.BodySubscribers.ofByteArray();
    publisher.subscribe(
        new Flow.Subscriber<>() {
          @Override
          public void onSubscribe(Flow.Subscription subscription) {
            subscriber.onSubscribe(subscription);
          }

          @Override
          public void onNext(ByteBuffer item) {
            subscriber.onNext(List.of(item));
          }

          @Override
          public void onError(Throwable throwable) {
            subscriber.onError(throwable);
          }

          @Override
          public void onComplete() {
            subscriber.onComplete();
          }
        });
    return subscriber.getBody().toCompletableFuture().join();
  }
}
