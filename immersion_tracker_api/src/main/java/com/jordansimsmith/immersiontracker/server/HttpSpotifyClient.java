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
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class HttpSpotifyClient implements SpotifyClient {
  @VisibleForTesting static final String SECRET = "immersion_tracker_api";
  private static final int LIST_PAGE_SIZE = 50;

  private final URI apiBaseUri;
  private final URI accountsBaseUri;
  private final ObjectMapper objectMapper;
  private final Secrets secrets;
  private final HttpClient httpClient;

  public HttpSpotifyClient(
      URI apiBaseUri,
      URI accountsBaseUri,
      ObjectMapper objectMapper,
      Secrets secrets,
      HttpClient httpClient) {
    this.apiBaseUri = apiBaseUri;
    this.accountsBaseUri = accountsBaseUri;
    this.objectMapper = objectMapper;
    this.secrets = secrets;
    this.httpClient = httpClient;
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record TokenResponse(@JsonProperty("access_token") @Nullable String accessToken) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record EpisodeResponse(
      @JsonProperty("id") @Nullable String id,
      @JsonProperty("name") @Nullable String name,
      @JsonProperty("duration_ms") @Nullable Long durationMs,
      @JsonProperty("release_date") @Nullable String releaseDate,
      @JsonProperty("release_date_precision") @Nullable String releaseDatePrecision,
      @JsonProperty("show") @Nullable EpisodeShow show) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record EpisodeShow(
      @JsonProperty("id") @Nullable String id,
      @JsonProperty("name") @Nullable String name,
      @JsonProperty("images") @Nullable List<@Nullable SpotifyImage> images) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record SpotifyImage(@JsonProperty("url") @Nullable String url) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ShowEpisodesResponse(
      @JsonProperty("items") @Nullable List<@Nullable ShowEpisodeItem> items,
      @JsonProperty("next") @Nullable String next) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ShowEpisodeItem(
      @JsonProperty("id") @Nullable String id,
      @JsonProperty("name") @Nullable String name,
      @JsonProperty("duration_ms") @Nullable Long durationMs,
      @JsonProperty("release_date") @Nullable String releaseDate,
      @JsonProperty("release_date_precision") @Nullable String releaseDatePrecision) {}

  @Override
  public EpisodeDetails getEpisode(String episodeId) {
    try {
      return doGetEpisode(episodeId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  @Override
  public List<Episode> findShowEpisodes(String showId) {
    try {
      return doFindShowEpisodes(showId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private EpisodeDetails doGetEpisode(String episodeId) throws IOException, InterruptedException {
    var accessToken = getAccessToken();

    var request =
        HttpRequest.newBuilder()
            .uri(apiBaseUri.resolve("/v1/episodes/" + episodeId))
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + accessToken)
            .GET()
            .build();

    var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() != 200) {
      throw new IOException(
          "Spotify API request failed with status code "
              + response.statusCode()
              + " and body: "
              + response.body());
    }

    var episodeResponse = objectMapper.readValue(response.body(), EpisodeResponse.class);

    Preconditions.checkState(
        episodeId.equals(episodeResponse.id()),
        "Expected episode ID %s, got %s",
        episodeId,
        episodeResponse.id());

    Preconditions.checkNotNull(episodeResponse.name(), "Episode name is null");
    Preconditions.checkNotNull(episodeResponse.show(), "Episode show is null");
    Preconditions.checkNotNull(episodeResponse.show().id(), "Show ID is null");
    Preconditions.checkNotNull(episodeResponse.show().name(), "Show name is null");
    Preconditions.checkNotNull(episodeResponse.durationMs(), "Episode duration is null");
    Preconditions.checkNotNull(episodeResponse.releaseDate(), "Episode release date is null");
    Preconditions.checkNotNull(
        episodeResponse.releaseDatePrecision(), "Episode release date precision is null");

    var duration = Duration.ofMillis(episodeResponse.durationMs());
    var showArtworkUrl = selectFirstImageUrl(episodeResponse.show().images());
    var releaseDate =
        parseReleaseDate(episodeResponse.releaseDate(), episodeResponse.releaseDatePrecision());

    return new EpisodeDetails(
        episodeId,
        episodeResponse.name(),
        episodeResponse.show().id(),
        episodeResponse.show().name(),
        showArtworkUrl,
        duration,
        releaseDate);
  }

  private List<Episode> doFindShowEpisodes(String showId) throws IOException, InterruptedException {
    var accessToken = getAccessToken();
    var episodes = new ArrayList<Episode>();

    var nextUri = apiBaseUri.resolve("/v1/shows/" + showId + "/episodes?limit=" + LIST_PAGE_SIZE);
    while (nextUri != null) {
      var request =
          HttpRequest.newBuilder()
              .uri(nextUri)
              .header("Accept", "application/json")
              .header("Authorization", "Bearer " + accessToken)
              .GET()
              .build();

      var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

      if (response.statusCode() != 200) {
        throw new IOException(
            "Spotify API request failed with status code "
                + response.statusCode()
                + " and body: "
                + response.body());
      }

      var pageResponse = objectMapper.readValue(response.body(), ShowEpisodesResponse.class);
      var items = pageResponse.items() != null ? pageResponse.items() : List.<ShowEpisodeItem>of();

      for (var item : items) {
        // spotify api returns null items for unavailable/geo-restricted episodes
        if (item == null) {
          continue;
        }
        Preconditions.checkNotNull(item.id(), "Show episode ID is null");
        Preconditions.checkNotNull(item.name(), "Show episode name is null");
        Preconditions.checkNotNull(item.durationMs(), "Show episode duration is null");
        Preconditions.checkNotNull(item.releaseDate(), "Show episode release date is null");
        Preconditions.checkNotNull(
            item.releaseDatePrecision(), "Show episode release date precision is null");

        episodes.add(
            new Episode(
                item.id(),
                item.name(),
                Duration.ofMillis(item.durationMs()),
                parseReleaseDate(item.releaseDate(), item.releaseDatePrecision())));
      }

      nextUri = pageResponse.next() != null ? URI.create(pageResponse.next()) : null;
    }

    return episodes;
  }

  private @Nullable String selectFirstImageUrl(@Nullable List<@Nullable SpotifyImage> images) {
    if (images == null || images.isEmpty()) {
      return null;
    }
    var first = images.get(0);
    return first != null ? first.url() : null;
  }

  @VisibleForTesting
  static LocalDate parseReleaseDate(String releaseDate, String precision) {
    try {
      return switch (precision) {
        case "day" -> LocalDate.parse(releaseDate);
        case "month" -> YearMonth.parse(releaseDate).atDay(1);
        case "year" -> LocalDate.of(Integer.parseInt(releaseDate), 1, 1);
        default ->
            throw new IllegalArgumentException("Unknown release_date_precision: " + precision);
      };
    } catch (DateTimeParseException | NumberFormatException e) {
      throw new IllegalArgumentException(
          "Invalid release_date '" + releaseDate + "' for precision '" + precision + "'", e);
    }
  }

  private String getAccessToken() throws IOException, InterruptedException {
    var secret = secrets.get(SECRET);
    var secretTree = objectMapper.readTree(secret);
    var clientId = secretTree.get("spotify_client_id").asText(null);
    var clientSecret = secretTree.get("spotify_client_secret").asText(null);
    Preconditions.checkNotNull(clientId, "spotify_client_id not found in secret");
    Preconditions.checkNotNull(clientSecret, "spotify_client_secret not found in secret");

    var credentials = clientId + ":" + clientSecret;
    var encodedCredentials = Base64.getEncoder().encodeToString(credentials.getBytes());

    var request =
        HttpRequest.newBuilder()
            .uri(accountsBaseUri.resolve("/api/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Authorization", "Basic " + encodedCredentials)
            .POST(HttpRequest.BodyPublishers.ofString("grant_type=client_credentials"))
            .build();

    var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() != 200) {
      throw new IOException(
          "Spotify token request failed with status code "
              + response.statusCode()
              + " and body: "
              + response.body());
    }

    var tokenResponse = objectMapper.readValue(response.body(), TokenResponse.class);
    Preconditions.checkNotNull(tokenResponse.accessToken(), "Access token is null");

    return tokenResponse.accessToken();
  }
}
