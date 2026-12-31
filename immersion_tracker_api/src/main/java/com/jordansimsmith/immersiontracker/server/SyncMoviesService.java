package com.jordansimsmith.immersiontracker.server;

import com.google.common.base.Preconditions;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import com.jordansimsmith.immersiontracker.client.SyncMoviesResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class SyncMoviesService {
  private final Clock clock;
  private final DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private final TmdbClient tmdbClient;

  public SyncMoviesService(
      DynamoDbTable<ImmersionTrackerItem> table, Clock clock, TmdbClient tmdbClient) {
    this.immersionTrackerTable = table;
    this.clock = clock;
    this.tmdbClient = tmdbClient;
  }

  public SyncMoviesResponse syncMovies(RequestContext ctx, SyncMoviesRequest request) {
    var user = ctx.user();

    var now = clock.now();
    var moviesAdded = 0;

    for (var movie : request.movies()) {
      Preconditions.checkArgument(movie.tmdbId() > 0, "tmdb_id must be positive");
      var existingMovie =
          immersionTrackerTable.getItem(
              Key.builder()
                  .partitionValue(ImmersionTrackerItem.formatPk(user))
                  .sortValue(ImmersionTrackerItem.formatMovieSk(movie.fileName()))
                  .build());

      if (existingMovie != null) {
        continue;
      }

      var tmdbMovie = tmdbClient.getMovie(movie.tmdbId());
      var movieItem =
          ImmersionTrackerItem.createMovie(
              user,
              movie.fileName(),
              tmdbMovie.id(),
              tmdbMovie.name(),
              tmdbMovie.image(),
              tmdbMovie.duration(),
              now);
      immersionTrackerTable.putItem(movieItem);
      moviesAdded++;
    }

    return new SyncMoviesResponse(moviesAdded);
  }
}
