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
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class HttpYoutubeClient implements YoutubeClient {
  @VisibleForTesting static final String SECRET = "immersion_tracker_api";
  private static final Pattern ISO_8601_DURATION_PATTERN =
      Pattern.compile("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?");

  private final URI baseUri;
  private final ObjectMapper objectMapper;
  private final Secrets secrets;
  private final HttpClient httpClient;

  public HttpYoutubeClient(
      URI baseUri, ObjectMapper objectMapper, Secrets secrets, HttpClient httpClient) {
    this.baseUri = baseUri;
    this.objectMapper = objectMapper;
    this.secrets = secrets;
    this.httpClient = httpClient;
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record VideoListResponse(@JsonProperty("items") @Nullable List<VideoItem> items) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record VideoItem(
      @JsonProperty("id") @Nullable String id,
      @JsonProperty("snippet") @Nullable VideoSnippet snippet,
      @JsonProperty("contentDetails") @Nullable VideoContentDetails contentDetails) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record VideoSnippet(
      @JsonProperty("title") @Nullable String title,
      @JsonProperty("channelId") @Nullable String channelId,
      @JsonProperty("channelTitle") @Nullable String channelTitle) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record VideoContentDetails(@JsonProperty("duration") @Nullable String duration) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ChannelListResponse(@JsonProperty("items") @Nullable List<ChannelItem> items) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ChannelItem(
      @JsonProperty("id") @Nullable String id,
      @JsonProperty("snippet") @Nullable ChannelSnippet snippet) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ChannelSnippet(
      @JsonProperty("title") @Nullable String title,
      @JsonProperty("thumbnails") @Nullable ChannelThumbnails thumbnails) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ChannelThumbnails(
      @JsonProperty("default") @Nullable Thumbnail defaultThumbnail,
      @JsonProperty("medium") @Nullable Thumbnail medium,
      @JsonProperty("high") @Nullable Thumbnail high) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record Thumbnail(@JsonProperty("url") @Nullable String url) {}

  @Override
  public Video getVideo(String videoId) {
    try {
      return doGetVideo(videoId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private Video doGetVideo(String videoId) throws IOException, InterruptedException {
    var secret = secrets.get(SECRET);
    var apiKey = objectMapper.readTree(secret).get("youtube_api_key").asText(null);
    Preconditions.checkNotNull(apiKey, "youtube_api_key not found in secret");

    var request =
        HttpRequest.newBuilder()
            .uri(
                baseUri.resolve(
                    "/youtube/v3/videos"
                        + "?part=id,snippet,contentDetails"
                        + "&id="
                        + videoId
                        + "&key="
                        + apiKey))
            .header("Accept", "application/json")
            .GET()
            .build();

    var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() != 200) {
      throw new IOException(
          "YouTube API request failed with status code "
              + response.statusCode()
              + " and body: "
              + response.body());
    }

    var responseBody = objectMapper.readValue(response.body(), VideoListResponse.class);

    Preconditions.checkNotNull(responseBody.items(), "YouTube items are null");
    Preconditions.checkState(
        responseBody.items().size() == 1,
        "Expected exactly 1 video, got %s",
        responseBody.items().size());

    var item = responseBody.items().get(0);
    Preconditions.checkState(
        videoId.equals(item.id()), "Expected video ID %s, got %s", videoId, item.id());

    Preconditions.checkNotNull(item.snippet(), "Video snippet is null");
    Preconditions.checkNotNull(item.contentDetails(), "Video content details are null");
    Preconditions.checkNotNull(item.snippet().title(), "Video title is null");
    Preconditions.checkNotNull(item.snippet().channelId(), "Channel ID is null");
    Preconditions.checkNotNull(item.snippet().channelTitle(), "Channel title is null");
    Preconditions.checkNotNull(item.contentDetails().duration(), "Video duration is null");

    var duration = parseIso8601Duration(item.contentDetails().duration());

    return new Video(
        videoId,
        item.snippet().title(),
        item.snippet().channelId(),
        item.snippet().channelTitle(),
        duration);
  }

  @Override
  public Channel getChannel(String channelId) {
    try {
      return doGetChannel(channelId);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private Channel doGetChannel(String channelId) throws IOException, InterruptedException {
    var secret = secrets.get(SECRET);
    var apiKey = objectMapper.readTree(secret).get("youtube_api_key").asText(null);
    Preconditions.checkNotNull(apiKey, "youtube_api_key not found in secret");

    var request =
        HttpRequest.newBuilder()
            .uri(
                baseUri.resolve(
                    "/youtube/v3/channels"
                        + "?part=snippet"
                        + "&id="
                        + channelId
                        + "&key="
                        + apiKey))
            .header("Accept", "application/json")
            .GET()
            .build();

    var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() != 200) {
      throw new IOException(
          "YouTube API request failed with status code "
              + response.statusCode()
              + " and body: "
              + response.body());
    }

    var responseBody = objectMapper.readValue(response.body(), ChannelListResponse.class);

    Preconditions.checkNotNull(responseBody.items(), "YouTube items are null");
    Preconditions.checkState(
        responseBody.items().size() == 1,
        "Expected exactly 1 channel, got %s",
        responseBody.items().size());

    var item = responseBody.items().get(0);
    Preconditions.checkState(
        channelId.equals(item.id()), "Expected channel ID %s, got %s", channelId, item.id());

    Preconditions.checkNotNull(item.snippet(), "Channel snippet is null");
    Preconditions.checkNotNull(item.snippet().title(), "Channel title is null");

    var artworkUrl = selectBestThumbnail(item.snippet().thumbnails());

    return new Channel(channelId, item.snippet().title(), artworkUrl);
  }

  private @Nullable String selectBestThumbnail(@Nullable ChannelThumbnails thumbnails) {
    if (thumbnails == null) {
      return null;
    }
    if (thumbnails.high() != null && thumbnails.high().url() != null) {
      return thumbnails.high().url();
    }
    if (thumbnails.medium() != null && thumbnails.medium().url() != null) {
      return thumbnails.medium().url();
    }
    if (thumbnails.defaultThumbnail() != null && thumbnails.defaultThumbnail().url() != null) {
      return thumbnails.defaultThumbnail().url();
    }
    return null;
  }

  @VisibleForTesting
  static Duration parseIso8601Duration(String iso8601Duration) {
    var matcher = ISO_8601_DURATION_PATTERN.matcher(iso8601Duration);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid ISO 8601 duration format: " + iso8601Duration);
    }

    var hours = matcher.group(1) != null ? Long.parseLong(matcher.group(1)) : 0;
    var minutes = matcher.group(2) != null ? Long.parseLong(matcher.group(2)) : 0;
    var seconds = matcher.group(3) != null ? Long.parseLong(matcher.group(3)) : 0;

    return Duration.ofHours(hours).plusMinutes(minutes).plusSeconds(seconds);
  }
}
