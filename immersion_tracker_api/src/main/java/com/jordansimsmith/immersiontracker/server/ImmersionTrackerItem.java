package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.dynamodb.DurationSecondsConverter;
import com.jordansimsmith.dynamodb.EpochSecondConverter;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.extensions.annotations.DynamoDbVersionAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.*;

@DynamoDbBean
@NullMarked
public class ImmersionTrackerItem {
  public static final String DELIMITER = "#";
  public static final String USER_PREFIX = "USER" + DELIMITER;
  public static final String EPISODE_PREFIX = "EPISODE" + DELIMITER;
  public static final String SHOW_PREFIX = "SHOW" + DELIMITER;
  public static final String MOVIE_PREFIX = "MOVIE" + DELIMITER;
  public static final String YOUTUBEVIDEO_PREFIX = "YOUTUBEVIDEO" + DELIMITER;
  public static final String YOUTUBECHANNEL_PREFIX = "YOUTUBECHANNEL" + DELIMITER;
  public static final String SPOTIFYEPISODE_PREFIX = "SPOTIFYEPISODE" + DELIMITER;
  public static final String SPOTIFYSHOW_PREFIX = "SPOTIFYSHOW" + DELIMITER;

  public static final String PK = "pk";
  public static final String SK = "sk";
  public static final String USER = "user";
  public static final String FOLDER_NAME = "folder_name";
  public static final String FILE_NAME = "file_name";
  public static final String TIMESTAMP = "timestamp";
  public static final String TVDB_ID = "tvdb_id";
  public static final String TVDB_NAME = "tvdb_name";
  public static final String TVDB_IMAGE = "tvdb_image";
  public static final String TVDB_AVERAGE_RUNTIME = "tvdb_average_runtime";
  public static final String TMDB_ID = "tmdb_id";
  public static final String TMDB_NAME = "tmdb_name";
  public static final String TMDB_IMAGE = "tmdb_image";
  public static final String YOUTUBE_VIDEO_ID = "youtube_video_id";
  public static final String YOUTUBE_VIDEO_TITLE = "youtube_video_title";
  public static final String YOUTUBE_CHANNEL_ID = "youtube_channel_id";
  public static final String YOUTUBE_CHANNEL_TITLE = "youtube_channel_title";
  public static final String YOUTUBE_CHANNEL_ARTWORK_URL = "youtube_channel_artwork_url";
  public static final String YOUTUBE_VIDEO_DURATION = "youtube_video_duration";
  public static final String SPOTIFY_EPISODE_ID = "spotify_episode_id";
  public static final String SPOTIFY_EPISODE_TITLE = "spotify_episode_title";
  public static final String SPOTIFY_SHOW_ID = "spotify_show_id";
  public static final String SPOTIFY_SHOW_NAME = "spotify_show_name";
  public static final String SPOTIFY_SHOW_ARTWORK_URL = "spotify_show_artwork_url";
  public static final String SPOTIFY_EPISODE_DURATION = "spotify_episode_duration";
  public static final String MOVIE_DURATION = "movie_duration";
  public static final String VERSION = "version";

  private @Nullable String pk;
  private @Nullable String sk;
  private @Nullable String user;
  private @Nullable String folderName;
  private @Nullable String fileName;
  private @Nullable Instant timestamp;
  private @Nullable Integer tvdbId;
  private @Nullable String tvdbName;
  private @Nullable String tvdbImage;
  private @Nullable Duration tvdbAverageRuntime;
  private @Nullable Integer tmdbId;
  private @Nullable String tmdbName;
  private @Nullable String tmdbImage;
  private @Nullable String youtubeVideoId;
  private @Nullable String youtubeVideoTitle;
  private @Nullable String youtubeChannelId;
  private @Nullable String youtubeChannelTitle;
  private @Nullable String youtubeChannelArtworkUrl;
  private @Nullable Duration youtubeVideoDuration;
  private @Nullable String spotifyEpisodeId;
  private @Nullable String spotifyEpisodeTitle;
  private @Nullable String spotifyShowId;
  private @Nullable String spotifyShowName;
  private @Nullable String spotifyShowArtworkUrl;
  private @Nullable Duration spotifyEpisodeDuration;
  private @Nullable Duration movieDuration;
  private @Nullable Long version;

  @DynamoDbPartitionKey
  @DynamoDbAttribute(PK)
  public String getPk() {
    return Objects.requireNonNull(pk);
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  @DynamoDbAttribute(SK)
  public String getSk() {
    return Objects.requireNonNull(sk);
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  @DynamoDbAttribute(USER)
  public String getUser() {
    return Objects.requireNonNull(user);
  }

  public void setUser(String user) {
    this.user = user;
  }

  @DynamoDbAttribute(FOLDER_NAME)
  public @Nullable String getFolderName() {
    return folderName;
  }

  public void setFolderName(@Nullable String folderName) {
    this.folderName = folderName;
  }

  @DynamoDbAttribute(FILE_NAME)
  public @Nullable String getFileName() {
    return fileName;
  }

  public void setFileName(@Nullable String fileName) {
    this.fileName = fileName;
  }

  @DynamoDbAttribute(TIMESTAMP)
  @DynamoDbConvertedBy(EpochSecondConverter.class)
  public @Nullable Instant getTimestamp() {
    return timestamp;
  }

  public void setTimestamp(@Nullable Instant timestamp) {
    this.timestamp = timestamp;
  }

  @DynamoDbAttribute(TVDB_ID)
  public @Nullable Integer getTvdbId() {
    return tvdbId;
  }

  public void setTvdbId(@Nullable Integer tvdbId) {
    this.tvdbId = tvdbId;
  }

  @DynamoDbAttribute(TVDB_NAME)
  public @Nullable String getTvdbName() {
    return tvdbName;
  }

  public void setTvdbName(@Nullable String tvdbName) {
    this.tvdbName = tvdbName;
  }

  @DynamoDbAttribute(TVDB_IMAGE)
  public @Nullable String getTvdbImage() {
    return tvdbImage;
  }

  public void setTvdbImage(@Nullable String tvdbImage) {
    this.tvdbImage = tvdbImage;
  }

  @DynamoDbAttribute(TVDB_AVERAGE_RUNTIME)
  @DynamoDbConvertedBy(DurationSecondsConverter.class)
  public @Nullable Duration getTvdbAverageRuntime() {
    return tvdbAverageRuntime;
  }

  public void setTvdbAverageRuntime(@Nullable Duration tvdbAverageRuntime) {
    this.tvdbAverageRuntime = tvdbAverageRuntime;
  }

  @DynamoDbAttribute(TMDB_ID)
  public @Nullable Integer getTmdbId() {
    return tmdbId;
  }

  public void setTmdbId(@Nullable Integer tmdbId) {
    this.tmdbId = tmdbId;
  }

  @DynamoDbAttribute(TMDB_NAME)
  public @Nullable String getTmdbName() {
    return tmdbName;
  }

  public void setTmdbName(@Nullable String tmdbName) {
    this.tmdbName = tmdbName;
  }

  @DynamoDbAttribute(TMDB_IMAGE)
  public @Nullable String getTmdbImage() {
    return tmdbImage;
  }

  public void setTmdbImage(@Nullable String tmdbImage) {
    this.tmdbImage = tmdbImage;
  }

  @DynamoDbAttribute(YOUTUBE_VIDEO_ID)
  public @Nullable String getYoutubeVideoId() {
    return youtubeVideoId;
  }

  public void setYoutubeVideoId(@Nullable String youtubeVideoId) {
    this.youtubeVideoId = youtubeVideoId;
  }

  @DynamoDbAttribute(YOUTUBE_VIDEO_TITLE)
  public @Nullable String getYoutubeVideoTitle() {
    return youtubeVideoTitle;
  }

  public void setYoutubeVideoTitle(@Nullable String youtubeVideoTitle) {
    this.youtubeVideoTitle = youtubeVideoTitle;
  }

  @DynamoDbAttribute(YOUTUBE_CHANNEL_ID)
  public @Nullable String getYoutubeChannelId() {
    return youtubeChannelId;
  }

  public void setYoutubeChannelId(@Nullable String youtubeChannelId) {
    this.youtubeChannelId = youtubeChannelId;
  }

  @DynamoDbAttribute(YOUTUBE_CHANNEL_TITLE)
  public @Nullable String getYoutubeChannelTitle() {
    return youtubeChannelTitle;
  }

  public void setYoutubeChannelTitle(@Nullable String youtubeChannelTitle) {
    this.youtubeChannelTitle = youtubeChannelTitle;
  }

  @DynamoDbAttribute(YOUTUBE_CHANNEL_ARTWORK_URL)
  public @Nullable String getYoutubeChannelArtworkUrl() {
    return youtubeChannelArtworkUrl;
  }

  public void setYoutubeChannelArtworkUrl(@Nullable String youtubeChannelArtworkUrl) {
    this.youtubeChannelArtworkUrl = youtubeChannelArtworkUrl;
  }

  @DynamoDbAttribute(YOUTUBE_VIDEO_DURATION)
  @DynamoDbConvertedBy(DurationSecondsConverter.class)
  public @Nullable Duration getYoutubeVideoDuration() {
    return youtubeVideoDuration;
  }

  public void setYoutubeVideoDuration(@Nullable Duration youtubeVideoDuration) {
    this.youtubeVideoDuration = youtubeVideoDuration;
  }

  @DynamoDbAttribute(SPOTIFY_EPISODE_ID)
  public @Nullable String getSpotifyEpisodeId() {
    return spotifyEpisodeId;
  }

  public void setSpotifyEpisodeId(@Nullable String spotifyEpisodeId) {
    this.spotifyEpisodeId = spotifyEpisodeId;
  }

  @DynamoDbAttribute(SPOTIFY_EPISODE_TITLE)
  public @Nullable String getSpotifyEpisodeTitle() {
    return spotifyEpisodeTitle;
  }

  public void setSpotifyEpisodeTitle(@Nullable String spotifyEpisodeTitle) {
    this.spotifyEpisodeTitle = spotifyEpisodeTitle;
  }

  @DynamoDbAttribute(SPOTIFY_SHOW_ID)
  public @Nullable String getSpotifyShowId() {
    return spotifyShowId;
  }

  public void setSpotifyShowId(@Nullable String spotifyShowId) {
    this.spotifyShowId = spotifyShowId;
  }

  @DynamoDbAttribute(SPOTIFY_SHOW_NAME)
  public @Nullable String getSpotifyShowName() {
    return spotifyShowName;
  }

  public void setSpotifyShowName(@Nullable String spotifyShowName) {
    this.spotifyShowName = spotifyShowName;
  }

  @DynamoDbAttribute(SPOTIFY_SHOW_ARTWORK_URL)
  public @Nullable String getSpotifyShowArtworkUrl() {
    return spotifyShowArtworkUrl;
  }

  public void setSpotifyShowArtworkUrl(@Nullable String spotifyShowArtworkUrl) {
    this.spotifyShowArtworkUrl = spotifyShowArtworkUrl;
  }

  @DynamoDbAttribute(SPOTIFY_EPISODE_DURATION)
  @DynamoDbConvertedBy(DurationSecondsConverter.class)
  public @Nullable Duration getSpotifyEpisodeDuration() {
    return spotifyEpisodeDuration;
  }

  public void setSpotifyEpisodeDuration(@Nullable Duration spotifyEpisodeDuration) {
    this.spotifyEpisodeDuration = spotifyEpisodeDuration;
  }

  @DynamoDbAttribute(MOVIE_DURATION)
  @DynamoDbConvertedBy(DurationSecondsConverter.class)
  public @Nullable Duration getMovieDuration() {
    return movieDuration;
  }

  public void setMovieDuration(@Nullable Duration movieDuration) {
    this.movieDuration = movieDuration;
  }

  @DynamoDbVersionAttribute()
  @DynamoDbAttribute(VERSION)
  public @Nullable Long getVersion() {
    return version;
  }

  public void setVersion(@Nullable Long version) {
    this.version = version;
  }

  @Override
  public String toString() {
    return "ImmersionTrackerItem{"
        + "pk='"
        + pk
        + '\''
        + ", sk='"
        + sk
        + '\''
        + ", user='"
        + user
        + '\''
        + ", folderName='"
        + folderName
        + '\''
        + ", fileName='"
        + fileName
        + '\''
        + ", timestamp="
        + timestamp
        + ", tvdbId="
        + tvdbId
        + ", tvdbName="
        + tvdbName
        + ", tvdbImage='"
        + tvdbImage
        + '\''
        + ", tmdbId="
        + tmdbId
        + ", tmdbName='"
        + tmdbName
        + '\''
        + ", tmdbImage='"
        + tmdbImage
        + '\''
        + ", youtubeVideoId='"
        + youtubeVideoId
        + '\''
        + ", youtubeVideoTitle='"
        + youtubeVideoTitle
        + '\''
        + ", youtubeChannelId='"
        + youtubeChannelId
        + '\''
        + ", youtubeChannelTitle='"
        + youtubeChannelTitle
        + '\''
        + ", youtubeChannelArtworkUrl='"
        + youtubeChannelArtworkUrl
        + '\''
        + ", youtubeVideoDuration="
        + youtubeVideoDuration
        + ", spotifyEpisodeId='"
        + spotifyEpisodeId
        + '\''
        + ", spotifyEpisodeTitle='"
        + spotifyEpisodeTitle
        + '\''
        + ", spotifyShowId='"
        + spotifyShowId
        + '\''
        + ", spotifyShowName='"
        + spotifyShowName
        + '\''
        + ", spotifyShowArtworkUrl='"
        + spotifyShowArtworkUrl
        + '\''
        + ", spotifyEpisodeDuration="
        + spotifyEpisodeDuration
        + ", movieDuration="
        + movieDuration
        + '}';
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    ImmersionTrackerItem that = (ImmersionTrackerItem) o;
    return Objects.equals(pk, that.pk)
        && Objects.equals(sk, that.sk)
        && Objects.equals(user, that.user)
        && Objects.equals(folderName, that.folderName)
        && Objects.equals(fileName, that.fileName)
        && Objects.equals(timestamp, that.timestamp)
        && Objects.equals(tvdbId, that.tvdbId)
        && Objects.equals(tvdbName, that.tvdbName)
        && Objects.equals(tvdbImage, that.tvdbImage)
        && Objects.equals(tmdbId, that.tmdbId)
        && Objects.equals(tmdbName, that.tmdbName)
        && Objects.equals(tmdbImage, that.tmdbImage)
        && Objects.equals(youtubeVideoId, that.youtubeVideoId)
        && Objects.equals(youtubeVideoTitle, that.youtubeVideoTitle)
        && Objects.equals(youtubeChannelId, that.youtubeChannelId)
        && Objects.equals(youtubeChannelTitle, that.youtubeChannelTitle)
        && Objects.equals(youtubeChannelArtworkUrl, that.youtubeChannelArtworkUrl)
        && Objects.equals(youtubeVideoDuration, that.youtubeVideoDuration)
        && Objects.equals(spotifyEpisodeId, that.spotifyEpisodeId)
        && Objects.equals(spotifyEpisodeTitle, that.spotifyEpisodeTitle)
        && Objects.equals(spotifyShowId, that.spotifyShowId)
        && Objects.equals(spotifyShowName, that.spotifyShowName)
        && Objects.equals(spotifyShowArtworkUrl, that.spotifyShowArtworkUrl)
        && Objects.equals(spotifyEpisodeDuration, that.spotifyEpisodeDuration)
        && Objects.equals(movieDuration, that.movieDuration);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        pk,
        sk,
        user,
        folderName,
        fileName,
        timestamp,
        tvdbId,
        tvdbName,
        tvdbImage,
        tmdbId,
        tmdbName,
        tmdbImage,
        youtubeVideoId,
        youtubeVideoTitle,
        youtubeChannelId,
        youtubeChannelTitle,
        youtubeChannelArtworkUrl,
        youtubeVideoDuration,
        spotifyEpisodeId,
        spotifyEpisodeTitle,
        spotifyShowId,
        spotifyShowName,
        spotifyShowArtworkUrl,
        spotifyEpisodeDuration,
        movieDuration);
  }

  public static String formatPk(String user) {
    return USER_PREFIX + user;
  }

  public static String formatEpisodeSk(String folderName, String fileName) {
    return EPISODE_PREFIX + folderName + DELIMITER + fileName;
  }

  public static String formatShowSk(String folderName) {
    return SHOW_PREFIX + folderName;
  }

  public static String formatMovieSk(String fileName) {
    return MOVIE_PREFIX + fileName;
  }

  public static String formatYoutubeVideoSk(String videoId) {
    return YOUTUBEVIDEO_PREFIX + videoId;
  }

  public static String formatYoutubeChannelSk(String channelId) {
    return YOUTUBECHANNEL_PREFIX + channelId;
  }

  public static String formatSpotifyEpisodeSk(String episodeId) {
    return SPOTIFYEPISODE_PREFIX + episodeId;
  }

  public static String formatSpotifyShowSk(String showId) {
    return SPOTIFYSHOW_PREFIX + showId;
  }

  public static ImmersionTrackerItem createEpisode(
      String user, String folderName, String fileName, Instant timestamp) {
    var episode = new ImmersionTrackerItem();
    episode.setPk(formatPk(user));
    episode.setSk(formatEpisodeSk(folderName, fileName));
    episode.setFolderName(folderName);
    episode.setFileName(fileName);
    episode.setTimestamp(timestamp);
    episode.setUser(user);
    return episode;
  }

  public static ImmersionTrackerItem createShow(String user, String folderName) {
    var show = new ImmersionTrackerItem();
    show.setPk(formatPk(user));
    show.setSk(formatShowSk(folderName));
    show.setFolderName(folderName);
    show.setUser(user);
    return show;
  }

  public static ImmersionTrackerItem createYoutubeVideo(
      String user,
      String channelId,
      String videoId,
      String title,
      Duration duration,
      Instant timestamp) {
    var video = new ImmersionTrackerItem();
    video.setPk(formatPk(user));
    video.setSk(formatYoutubeVideoSk(videoId));
    video.setUser(user);
    video.setYoutubeVideoId(videoId);
    video.setYoutubeVideoTitle(title);
    video.setYoutubeChannelId(channelId);
    video.setYoutubeVideoDuration(duration);
    video.setTimestamp(timestamp);
    return video;
  }

  public static ImmersionTrackerItem createYoutubeChannel(
      String user, String channelId, String channelTitle, @Nullable String artworkUrl) {
    var channel = new ImmersionTrackerItem();
    channel.setPk(formatPk(user));
    channel.setSk(formatYoutubeChannelSk(channelId));
    channel.setUser(user);
    channel.setYoutubeChannelId(channelId);
    channel.setYoutubeChannelTitle(channelTitle);
    channel.setYoutubeChannelArtworkUrl(artworkUrl);
    return channel;
  }

  public static ImmersionTrackerItem createSpotifyEpisode(
      String user,
      String showId,
      String episodeId,
      String title,
      Duration duration,
      Instant timestamp) {
    var episode = new ImmersionTrackerItem();
    episode.setPk(formatPk(user));
    episode.setSk(formatSpotifyEpisodeSk(episodeId));
    episode.setUser(user);
    episode.setSpotifyEpisodeId(episodeId);
    episode.setSpotifyEpisodeTitle(title);
    episode.setSpotifyShowId(showId);
    episode.setSpotifyEpisodeDuration(duration);
    episode.setTimestamp(timestamp);
    return episode;
  }

  public static ImmersionTrackerItem createSpotifyShow(
      String user, String showId, String showName, @Nullable String artworkUrl) {
    var show = new ImmersionTrackerItem();
    show.setPk(formatPk(user));
    show.setSk(formatSpotifyShowSk(showId));
    show.setUser(user);
    show.setSpotifyShowId(showId);
    show.setSpotifyShowName(showName);
    show.setSpotifyShowArtworkUrl(artworkUrl);
    return show;
  }

  public static ImmersionTrackerItem createMovie(
      String user,
      String fileName,
      int tmdbId,
      String tmdbName,
      @Nullable String tmdbImage,
      Duration duration,
      Instant timestamp) {
    var movie = new ImmersionTrackerItem();
    movie.setPk(formatPk(user));
    movie.setSk(formatMovieSk(fileName));
    movie.setUser(user);
    movie.setFileName(fileName);
    movie.setTmdbId(tmdbId);
    movie.setTmdbName(tmdbName);
    movie.setTmdbImage(tmdbImage);
    movie.setMovieDuration(duration);
    movie.setTimestamp(timestamp);
    return movie;
  }
}
