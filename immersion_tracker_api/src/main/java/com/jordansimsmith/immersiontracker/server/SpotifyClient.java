package com.jordansimsmith.immersiontracker.server;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface SpotifyClient {
  record EpisodeDetails(
      String id,
      String title,
      String showId,
      String showName,
      @Nullable String showArtworkUrl,
      Duration duration,
      LocalDate releaseDate) {}

  record Episode(String id, String title, Duration duration, LocalDate releaseDate) {}

  EpisodeDetails getEpisode(String episodeId);

  List<Episode> findShowEpisodes(String showId);
}
