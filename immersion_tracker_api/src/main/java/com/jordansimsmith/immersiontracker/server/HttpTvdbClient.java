package com.jordansimsmith.immersiontracker.server;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.jordansimsmith.secrets.Secrets;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class HttpTvdbClient implements TvdbClient {
  @VisibleForTesting static final String SECRET = "immersion_tracker_api";

  private final URI baseUri;
  private final ObjectMapper objectMapper;
  private final Secrets secrets;
  private final HttpClient httpClient;

  public HttpTvdbClient(
      URI baseUri, ObjectMapper objectMapper, Secrets secrets, HttpClient httpClient) {
    this.baseUri = baseUri;
    this.objectMapper = objectMapper;
    this.secrets = secrets;
    this.httpClient = httpClient;
  }

  private record LoginRequest(@JsonProperty("apikey") String apiKey) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record LoginResponse(
      @JsonProperty("status") @Nullable String status,
      @JsonProperty("data") @Nullable LoginData data) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record LoginData(@JsonProperty("token") @Nullable String token) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record SeriesResponse(
      @JsonProperty("status") @Nullable String status,
      @JsonProperty("data") @Nullable SeriesData data) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record SeriesData(
      @JsonProperty("name") @Nullable String name,
      @JsonProperty @Nullable String image,
      @JsonProperty("averageRuntime") @Nullable Integer averageRuntimeMinutes) {}

  @Override
  public Show getShow(int id) {
    try {
      return doGetShow(id);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private Show doGetShow(int id) throws IOException, InterruptedException {
    var token = getToken();

    var seriesReq =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v4/series/" + id))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + token)
            .GET()
            .build();
    var seriesRes = httpClient.send(seriesReq, HttpResponse.BodyHandlers.ofString());

    if (seriesRes.statusCode() != 200) {
      throw new IOException(
          "tvdb.com series request failed with status code " + seriesRes.statusCode());
    }

    var seriesResBody = objectMapper.readValue(seriesRes.body(), SeriesResponse.class);
    if (!"success".equals(seriesResBody.status)) {
      throw new IOException("tvdb.com series request failed with status " + seriesResBody.status);
    }

    Preconditions.checkNotNull(seriesResBody.data);
    Preconditions.checkNotNull(seriesResBody.data.name);
    Preconditions.checkNotNull(seriesResBody.data.image);
    Preconditions.checkNotNull(seriesResBody.data.averageRuntimeMinutes);
    return new Show(
        id,
        seriesResBody.data.name,
        seriesResBody.data.image,
        Duration.ofMinutes(seriesResBody.data.averageRuntimeMinutes));
  }

  private String getToken() throws IOException, InterruptedException {
    var secret = secrets.get(SECRET);
    var apikey = objectMapper.readTree(secret).get("tvdb_api_key").asText(null);
    Preconditions.checkNotNull(apikey);

    var loginReq =
        HttpRequest.newBuilder()
            .uri(baseUri.resolve("/v4/login"))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    objectMapper.writeValueAsString(new LoginRequest(apikey))))
            .build();
    var loginRes = httpClient.send(loginReq, HttpResponse.BodyHandlers.ofString());

    if (loginRes.statusCode() != 200) {
      throw new IOException(
          "tvdb.com login request failed with status code " + loginRes.statusCode());
    }

    var loginResBody = objectMapper.readValue(loginRes.body(), LoginResponse.class);
    if (!"success".equals(loginResBody.status)) {
      throw new IOException("tvdb.com login request failed with status " + loginResBody.status);
    }

    Preconditions.checkNotNull(loginResBody.data);
    var token = loginResBody.data.token;
    Preconditions.checkNotNull(token);

    return token;
  }
}
