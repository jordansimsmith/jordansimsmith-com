package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.GetProgressRequest;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.CumulativeProgress;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.DailyActivity;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.Movie;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.Show;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.SpotifyShow;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse.YoutubeChannel;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

@NullMarked
public class GetProgressService {
  private static final ZoneId ZONE_ID = ZoneId.of("Pacific/Auckland");
  private static final Duration DEFAULT_EPISODE_DURATION = Duration.ofMinutes(20);
  private final Clock clock;
  private final DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;

  private record EpisodeShow(ImmersionTrackerItem episode, @Nullable ImmersionTrackerItem show) {}

  public GetProgressService(DynamoDbTable<ImmersionTrackerItem> table, Clock clock) {
    this.immersionTrackerTable = table;
    this.clock = clock;
  }

  public GetProgressResponse getProgress(RequestContext ctx, GetProgressRequest request) {
    var user = ctx.user();

    var query =
        immersionTrackerTable.query(
            QueryEnhancedRequest.builder()
                .queryConditional(
                    QueryConditional.keyEqualTo(
                        b -> b.partitionValue(ImmersionTrackerItem.formatPk(user))))
                .build());
    var items = query.items().stream().toList();

    var episodes =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.EPISODE_PREFIX))
            .toList();
    var shows =
        items.stream().filter(i -> i.getSk().startsWith(ImmersionTrackerItem.SHOW_PREFIX)).toList();
    var showsByFolderName =
        shows.stream()
            .collect(
                Collectors.toMap(
                    item -> Objects.requireNonNull(item.getFolderName()),
                    v -> v,
                    (existing, replacement) -> existing));
    var youtubeVideos =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.YOUTUBEVIDEO_PREFIX))
            .toList();
    var youtubeChannels =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.YOUTUBECHANNEL_PREFIX))
            .toList();
    var spotifyEpisodes =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.SPOTIFYEPISODE_PREFIX))
            .toList();
    var spotifyShows =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.SPOTIFYSHOW_PREFIX))
            .toList();
    var movies =
        items.stream()
            .filter(i -> i.getSk().startsWith(ImmersionTrackerItem.MOVIE_PREFIX))
            .toList();

    var now = clock.now();
    var today = now.atZone(ZONE_ID).truncatedTo(ChronoUnit.DAYS).toInstant();

    var totalEpisodesWatched = totalEpisodesWatched(episodes);
    var totalMoviesWatched = totalMoviesWatched(movies);
    var totalHoursWatched =
        totalHoursWatched(episodes, showsByFolderName, youtubeVideos, spotifyEpisodes, movies);
    var episodesWatchedToday = episodesWatchedToday(episodes, today);
    var moviesWatchedToday = moviesWatchedToday(movies, today);
    var youtubeVideosWatched = youtubeVideosWatched(youtubeVideos);
    var youtubeVideosWatchedToday = youtubeVideosWatchedToday(youtubeVideos, today);
    var spotifyEpisodesWatched = spotifyEpisodesWatched(spotifyEpisodes);
    var spotifyEpisodesWatchedToday = spotifyEpisodesWatchedToday(spotifyEpisodes, today);
    var daysSinceFirstEpisode =
        daysSinceFirstEpisode(episodes, youtubeVideos, spotifyEpisodes, movies, now);
    var weeklyTrendPercentage =
        weeklyTrendPercentage(
            episodes,
            showsByFolderName,
            youtubeVideos,
            spotifyEpisodes,
            movies,
            now,
            daysSinceFirstEpisode);
    var activity =
        dailyActivity(episodes, showsByFolderName, youtubeVideos, spotifyEpisodes, movies, now);
    var allTimeProgress =
        allTimeProgress(episodes, showsByFolderName, youtubeVideos, spotifyEpisodes, movies);
    var progresses = shows(episodes, shows);
    var channelProgresses = youtubeChannels(youtubeVideos, youtubeChannels);
    var spotifyShowProgresses = spotifyShows(spotifyEpisodes, spotifyShows);
    var movieProgresses = movies(movies);

    var res =
        new GetProgressResponse(
            totalEpisodesWatched,
            totalMoviesWatched,
            totalHoursWatched,
            episodesWatchedToday,
            moviesWatchedToday,
            youtubeVideosWatched,
            youtubeVideosWatchedToday,
            spotifyEpisodesWatched,
            spotifyEpisodesWatchedToday,
            daysSinceFirstEpisode,
            weeklyTrendPercentage,
            activity,
            allTimeProgress,
            progresses,
            channelProgresses,
            spotifyShowProgresses,
            movieProgresses);

    return res;
  }

  private int totalEpisodesWatched(List<ImmersionTrackerItem> episodes) {
    return episodes.size();
  }

  private int totalMoviesWatched(List<ImmersionTrackerItem> movies) {
    return movies.size();
  }

  private int totalHoursWatched(
      List<ImmersionTrackerItem> episodes,
      Map<String, ImmersionTrackerItem> showsByFolderName,
      List<ImmersionTrackerItem> youtubeVideos,
      List<ImmersionTrackerItem> spotifyEpisodes,
      List<ImmersionTrackerItem> movies) {
    var episodeDuration =
        episodes.stream()
            .map(e -> getEpisodeDuration(e, showsByFolderName))
            .reduce(Duration.ZERO, Duration::plus);
    var youtubeDuration =
        youtubeVideos.stream()
            .map(item -> Objects.requireNonNull(item.getYoutubeVideoDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var spotifyDuration =
        spotifyEpisodes.stream()
            .map(item -> Objects.requireNonNull(item.getSpotifyEpisodeDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var movieDuration =
        movies.stream()
            .map(item -> Objects.requireNonNull(item.getMovieDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    return (int)
        episodeDuration.plus(youtubeDuration).plus(spotifyDuration).plus(movieDuration).toHours();
  }

  private int episodesWatchedToday(List<ImmersionTrackerItem> episodes, Instant today) {
    return episodes.stream()
        .filter(e -> Objects.requireNonNull(e.getTimestamp()).isAfter(today))
        .toList()
        .size();
  }

  private int moviesWatchedToday(List<ImmersionTrackerItem> movies, Instant today) {
    return movies.stream()
        .filter(m -> Objects.requireNonNull(m.getTimestamp()).isAfter(today))
        .toList()
        .size();
  }

  private int youtubeVideosWatched(List<ImmersionTrackerItem> youtubeVideos) {
    return youtubeVideos.size();
  }

  private int youtubeVideosWatchedToday(List<ImmersionTrackerItem> youtubeVideos, Instant today) {
    return youtubeVideos.stream()
        .filter(v -> Objects.requireNonNull(v.getTimestamp()).isAfter(today))
        .toList()
        .size();
  }

  private int spotifyEpisodesWatched(List<ImmersionTrackerItem> spotifyEpisodes) {
    return spotifyEpisodes.size();
  }

  private int spotifyEpisodesWatchedToday(
      List<ImmersionTrackerItem> spotifyEpisodes, Instant today) {
    return spotifyEpisodes.stream()
        .filter(e -> Objects.requireNonNull(e.getTimestamp()).isAfter(today))
        .toList()
        .size();
  }

  private long daysSinceFirstEpisode(
      List<ImmersionTrackerItem> episodes,
      List<ImmersionTrackerItem> youtubeVideos,
      List<ImmersionTrackerItem> spotifyEpisodes,
      List<ImmersionTrackerItem> movies,
      Instant now) {
    var firstEpisodeWatched =
        episodes.stream()
            .map(item -> Objects.requireNonNull(item.getTimestamp()))
            .min(Instant::compareTo);
    var firstYoutubeWatched =
        youtubeVideos.stream()
            .map(item -> Objects.requireNonNull(item.getTimestamp()))
            .min(Instant::compareTo);
    var firstSpotifyWatched =
        spotifyEpisodes.stream()
            .map(item -> Objects.requireNonNull(item.getTimestamp()))
            .min(Instant::compareTo);
    var firstMovieWatched =
        movies.stream()
            .map(item -> Objects.requireNonNull(item.getTimestamp()))
            .min(Instant::compareTo);
    var firstContentWatched =
        Stream.of(firstEpisodeWatched, firstYoutubeWatched, firstSpotifyWatched, firstMovieWatched)
            .filter(Optional::isPresent)
            .map(Optional::get)
            .min(Instant::compareTo)
            .orElse(now);
    return ChronoUnit.DAYS.between(firstContentWatched, now);
  }

  private @Nullable Double weeklyTrendPercentage(
      List<ImmersionTrackerItem> episodes,
      Map<String, ImmersionTrackerItem> showsByFolderName,
      List<ImmersionTrackerItem> youtubeVideos,
      List<ImmersionTrackerItem> spotifyEpisodes,
      List<ImmersionTrackerItem> movies,
      Instant now,
      long daysSinceFirstEpisode) {
    if (daysSinceFirstEpisode < 14) {
      return null;
    }
    var sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);

    var lastWeekEpisodeDuration =
        episodes.stream()
            .filter(e -> Objects.requireNonNull(e.getTimestamp()).isAfter(sevenDaysAgo))
            .map(e -> getEpisodeDuration(e, showsByFolderName))
            .reduce(Duration.ZERO, Duration::plus);
    var lastWeekYoutubeDuration =
        youtubeVideos.stream()
            .filter(v -> Objects.requireNonNull(v.getTimestamp()).isAfter(sevenDaysAgo))
            .map(item -> Objects.requireNonNull(item.getYoutubeVideoDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var lastWeekSpotifyDuration =
        spotifyEpisodes.stream()
            .filter(e -> Objects.requireNonNull(e.getTimestamp()).isAfter(sevenDaysAgo))
            .map(item -> Objects.requireNonNull(item.getSpotifyEpisodeDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var lastWeekMovieDuration =
        movies.stream()
            .filter(m -> Objects.requireNonNull(m.getTimestamp()).isAfter(sevenDaysAgo))
            .map(item -> Objects.requireNonNull(item.getMovieDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var lastWeekDuration =
        lastWeekEpisodeDuration
            .plus(lastWeekYoutubeDuration)
            .plus(lastWeekSpotifyDuration)
            .plus(lastWeekMovieDuration);

    var totalEpisodeDuration =
        episodes.stream()
            .map(e -> getEpisodeDuration(e, showsByFolderName))
            .reduce(Duration.ZERO, Duration::plus);
    var totalYoutubeDuration =
        youtubeVideos.stream()
            .map(item -> Objects.requireNonNull(item.getYoutubeVideoDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var totalSpotifyDuration =
        spotifyEpisodes.stream()
            .map(item -> Objects.requireNonNull(item.getSpotifyEpisodeDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var totalMovieDuration =
        movies.stream()
            .map(item -> Objects.requireNonNull(item.getMovieDuration()))
            .reduce(Duration.ZERO, Duration::plus);
    var totalDuration =
        totalEpisodeDuration
            .plus(totalYoutubeDuration)
            .plus(totalSpotifyDuration)
            .plus(totalMovieDuration);

    var totalMinutesWatchedLastWeek = lastWeekDuration.toMinutes();
    var totalMinutesWatched = totalDuration.toMinutes();
    var averageMinutesPerWeek = (double) totalMinutesWatched / daysSinceFirstEpisode * 7;
    return ((totalMinutesWatchedLastWeek - averageMinutesPerWeek) / averageMinutesPerWeek) * 100;
  }

  private List<Show> shows(List<ImmersionTrackerItem> episodes, List<ImmersionTrackerItem> shows) {
    var showsByFolderName =
        shows.stream()
            .collect(
                Collectors.toMap(item -> Objects.requireNonNull(item.getFolderName()), v -> v));
    var showEpisodes =
        episodes.stream()
            .map(e -> new EpisodeShow(e, showsByFolderName.get(e.getFolderName())))
            .toList();
    var unknownShows = showEpisodes.stream().filter(e -> e.show() == null).toList();
    var unknownShowsProgress =
        !unknownShows.isEmpty()
            ? Stream.of(new Show(null, null, null, unknownShows.size()))
            : Stream.<Show>empty();
    var knownShows =
        showEpisodes.stream()
            .filter(e -> e.show() != null)
            .collect(Collectors.groupingBy(e -> Objects.requireNonNull(e.show().getTvdbId())));
    var knownShowsProgress =
        knownShows.values().stream()
            .map(
                e -> {
                  var show = Objects.requireNonNull(e.get(0).show());
                  var showId = show.getTvdbId() != null ? String.valueOf(show.getTvdbId()) : null;
                  return new Show(showId, show.getTvdbName(), show.getTvdbImage(), e.size());
                });
    return Stream.concat(unknownShowsProgress, knownShowsProgress)
        .sorted(Comparator.comparing(s -> s.episodesWatched(), Comparator.reverseOrder()))
        .toList();
  }

  private List<YoutubeChannel> youtubeChannels(
      List<ImmersionTrackerItem> youtubeVideos, List<ImmersionTrackerItem> youtubeChannels) {
    var channelsByChannelId =
        youtubeChannels.stream()
            .collect(
                Collectors.toMap(
                    item -> Objects.requireNonNull(item.getYoutubeChannelId()), v -> v));
    var videosByChannelId =
        youtubeVideos.stream()
            .collect(
                Collectors.groupingBy(item -> Objects.requireNonNull(item.getYoutubeChannelId())));
    return videosByChannelId.entrySet().stream()
        .map(
            entry -> {
              var channelId = entry.getKey();
              var videos = entry.getValue();
              var channel = channelsByChannelId.get(channelId);
              var channelName = channel != null ? channel.getYoutubeChannelTitle() : null;
              var artworkUrl = channel != null ? channel.getYoutubeChannelArtworkUrl() : null;
              return new YoutubeChannel(channelId, channelName, artworkUrl, videos.size());
            })
        .sorted(
            Comparator.comparing((YoutubeChannel c) -> c.videosWatched(), Comparator.reverseOrder())
                .thenComparing(
                    (a, b) ->
                        Comparator.nullsLast(Comparator.<String>naturalOrder())
                            .compare(a.channelName(), b.channelName())))
        .toList();
  }

  private List<SpotifyShow> spotifyShows(
      List<ImmersionTrackerItem> spotifyEpisodes, List<ImmersionTrackerItem> spotifyShows) {
    var showsByShowId =
        spotifyShows.stream()
            .collect(
                Collectors.toMap(item -> Objects.requireNonNull(item.getSpotifyShowId()), v -> v));
    var episodesByShowId =
        spotifyEpisodes.stream()
            .collect(
                Collectors.groupingBy(item -> Objects.requireNonNull(item.getSpotifyShowId())));
    return episodesByShowId.entrySet().stream()
        .map(
            entry -> {
              var showId = entry.getKey();
              var episodes = entry.getValue();
              var show = showsByShowId.get(showId);
              var showName = show != null ? show.getSpotifyShowName() : null;
              var artworkUrl = show != null ? show.getSpotifyShowArtworkUrl() : null;
              return new SpotifyShow(showId, showName, artworkUrl, episodes.size());
            })
        .sorted(
            Comparator.comparing((SpotifyShow s) -> s.episodesWatched(), Comparator.reverseOrder())
                .thenComparing(
                    (a, b) ->
                        Comparator.nullsLast(Comparator.<String>naturalOrder())
                            .compare(a.showName(), b.showName())))
        .toList();
  }

  private List<DailyActivity> dailyActivity(
      List<ImmersionTrackerItem> episodes,
      Map<String, ImmersionTrackerItem> showsByFolderName,
      List<ImmersionTrackerItem> youtubeVideos,
      List<ImmersionTrackerItem> spotifyEpisodes,
      List<ImmersionTrackerItem> movies,
      Instant now) {
    var result = new ArrayList<DailyActivity>();
    for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
      var dayStart =
          now.atZone(ZONE_ID).truncatedTo(ChronoUnit.DAYS).minusDays(daysAgo).toInstant();
      var dayEnd = dayStart.plus(1, ChronoUnit.DAYS);

      var episodeDuration =
          episodes.stream()
              .filter(
                  e ->
                      !Objects.requireNonNull(e.getTimestamp()).isBefore(dayStart)
                          && Objects.requireNonNull(e.getTimestamp()).isBefore(dayEnd))
              .map(e -> getEpisodeDuration(e, showsByFolderName))
              .reduce(Duration.ZERO, Duration::plus);
      var youtubeDuration =
          youtubeVideos.stream()
              .filter(
                  v ->
                      !Objects.requireNonNull(v.getTimestamp()).isBefore(dayStart)
                          && Objects.requireNonNull(v.getTimestamp()).isBefore(dayEnd))
              .map(item -> Objects.requireNonNull(item.getYoutubeVideoDuration()))
              .reduce(Duration.ZERO, Duration::plus);
      var spotifyDuration =
          spotifyEpisodes.stream()
              .filter(
                  e ->
                      !Objects.requireNonNull(e.getTimestamp()).isBefore(dayStart)
                          && Objects.requireNonNull(e.getTimestamp()).isBefore(dayEnd))
              .map(item -> Objects.requireNonNull(item.getSpotifyEpisodeDuration()))
              .reduce(Duration.ZERO, Duration::plus);
      var movieDuration =
          movies.stream()
              .filter(
                  m ->
                      !Objects.requireNonNull(m.getTimestamp()).isBefore(dayStart)
                          && Objects.requireNonNull(m.getTimestamp()).isBefore(dayEnd))
              .map(item -> Objects.requireNonNull(item.getMovieDuration()))
              .reduce(Duration.ZERO, Duration::plus);

      var dayDuration =
          episodeDuration.plus(youtubeDuration).plus(spotifyDuration).plus(movieDuration);
      result.add(new DailyActivity(daysAgo, (int) dayDuration.toMinutes()));
    }
    return result;
  }

  private List<CumulativeProgress> allTimeProgress(
      List<ImmersionTrackerItem> episodes,
      Map<String, ImmersionTrackerItem> showsByFolderName,
      List<ImmersionTrackerItem> youtubeVideos,
      List<ImmersionTrackerItem> spotifyEpisodes,
      List<ImmersionTrackerItem> movies) {
    var durationsByQuarter = new TreeMap<LocalDate, Duration>();

    for (var episode : episodes) {
      addProgress(
          durationsByQuarter,
          Objects.requireNonNull(episode.getTimestamp()),
          getEpisodeDuration(episode, showsByFolderName));
    }

    for (var video : youtubeVideos) {
      addProgress(
          durationsByQuarter,
          Objects.requireNonNull(video.getTimestamp()),
          Objects.requireNonNull(video.getYoutubeVideoDuration()));
    }

    for (var episode : spotifyEpisodes) {
      addProgress(
          durationsByQuarter,
          Objects.requireNonNull(episode.getTimestamp()),
          Objects.requireNonNull(episode.getSpotifyEpisodeDuration()));
    }

    for (var movie : movies) {
      addProgress(
          durationsByQuarter,
          Objects.requireNonNull(movie.getTimestamp()),
          Objects.requireNonNull(movie.getMovieDuration()));
    }

    if (durationsByQuarter.isEmpty()) {
      return List.of();
    }

    var labelFormatter = DateTimeFormatter.ofPattern("MMM uuuu", Locale.ENGLISH);
    var result = new ArrayList<CumulativeProgress>();
    var cumulativeDuration = Duration.ZERO;
    var cursor = durationsByQuarter.firstKey();
    var lastQuarter = durationsByQuarter.lastKey();
    while (!cursor.isAfter(lastQuarter)) {
      var duration = durationsByQuarter.getOrDefault(cursor, Duration.ZERO);
      cumulativeDuration = cumulativeDuration.plus(duration);
      var cumulativeHours = (int) cumulativeDuration.toHours();
      var label = cursor.format(labelFormatter);
      result.add(new CumulativeProgress(label, cumulativeHours));
      cursor = cursor.plusMonths(3);
    }
    return result;
  }

  private static void addProgress(
      Map<LocalDate, Duration> durationsByQuarter, Instant timestamp, Duration duration) {
    var zoned = timestamp.atZone(ZONE_ID);
    var zeroBasedMonth = zoned.getMonthValue() - 1;
    var quarterMonth = zeroBasedMonth - zeroBasedMonth % 3 + 1;
    var quarterStart = LocalDate.of(zoned.getYear(), quarterMonth, 1);
    durationsByQuarter.merge(quarterStart, duration, Duration::plus);
  }

  private List<Movie> movies(List<ImmersionTrackerItem> movies) {
    return movies.stream()
        .map(m -> new Movie(m.getFileName(), m.getTmdbName(), m.getTmdbImage()))
        .sorted(
            (a, b) ->
                Comparator.nullsLast(Comparator.<String>naturalOrder()).compare(a.name(), b.name()))
        .toList();
  }

  private Duration getEpisodeDuration(
      ImmersionTrackerItem episode, Map<String, ImmersionTrackerItem> showsByFolderName) {
    var show = showsByFolderName.get(episode.getFolderName());
    var showDuration = show != null ? show.getTvdbAverageRuntime() : null;
    return showDuration != null ? showDuration : DEFAULT_EPISODE_DURATION;
  }
}
