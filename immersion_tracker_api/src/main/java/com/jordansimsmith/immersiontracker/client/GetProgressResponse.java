package com.jordansimsmith.immersiontracker.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record GetProgressResponse(
    @JsonProperty("total_episodes_watched") int totalEpisodesWatched,
    @JsonProperty("total_movies_watched") int totalMoviesWatched,
    @JsonProperty("total_hours_watched") int totalHoursWatched,
    @JsonProperty("episodes_watched_today") int episodesWatchedToday,
    @JsonProperty("movies_watched_today") int moviesWatchedToday,
    @JsonProperty("youtube_videos_watched") int youtubeVideosWatched,
    @JsonProperty("youtube_videos_watched_today") int youtubeVideosWatchedToday,
    @JsonProperty("spotify_episodes_watched") int spotifyEpisodesWatched,
    @JsonProperty("spotify_episodes_watched_today") int spotifyEpisodesWatchedToday,
    @JsonProperty("days_since_first_episode") long daysSinceFirstEpisode,
    @Nullable @JsonProperty("weekly_trend_percentage") Double weeklyTrendPercentage,
    @JsonProperty("daily_activity") List<DailyActivity> dailyActivity,
    @JsonProperty("all_time_progress") List<CumulativeProgress> allTimeProgress,
    @JsonProperty("shows") List<Show> shows,
    @JsonProperty("youtube_channels") List<YoutubeChannel> youtubeChannels,
    @JsonProperty("spotify_shows") List<SpotifyShow> spotifyShows,
    @JsonProperty("movies") List<Movie> movies) {
  public record Show(
      @Nullable @JsonProperty("show_id") String showId,
      @Nullable @JsonProperty("name") String name,
      @Nullable @JsonProperty("artwork_url") String artworkUrl,
      @JsonProperty("episodes_watched") int episodesWatched) {}

  public record YoutubeChannel(
      @Nullable @JsonProperty("channel_id") String channelId,
      @Nullable @JsonProperty("channel_name") String channelName,
      @Nullable @JsonProperty("artwork_url") String artworkUrl,
      @JsonProperty("videos_watched") int videosWatched) {}

  public record SpotifyShow(
      @Nullable @JsonProperty("show_id") String showId,
      @Nullable @JsonProperty("show_name") String showName,
      @Nullable @JsonProperty("artwork_url") String artworkUrl,
      @JsonProperty("episodes_watched") int episodesWatched) {}

  public record Movie(
      @Nullable @JsonProperty("movie_id") String movieId,
      @Nullable @JsonProperty("name") String name,
      @Nullable @JsonProperty("artwork_url") String artworkUrl) {}

  public record DailyActivity(
      @JsonProperty("days_ago") int daysAgo, @JsonProperty("minutes_watched") int minutesWatched) {}

  public record CumulativeProgress(
      @JsonProperty("label") String label, @JsonProperty("cumulative_hours") int cumulativeHours) {}
}
