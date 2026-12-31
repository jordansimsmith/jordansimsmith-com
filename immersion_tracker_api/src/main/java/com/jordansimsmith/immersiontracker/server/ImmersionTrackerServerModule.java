package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.FindShowsResponse;
import com.jordansimsmith.immersiontracker.client.GetProgressRequest;
import com.jordansimsmith.immersiontracker.client.GetProgressResponse;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesRequest;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesResponse;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import com.jordansimsmith.immersiontracker.client.SyncMoviesResponse;
import com.jordansimsmith.immersiontracker.client.SyncSpotifyRequest;
import com.jordansimsmith.immersiontracker.client.SyncSpotifyResponse;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeRequest;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeResponse;
import com.jordansimsmith.immersiontracker.client.UpdateShowRequest;
import com.jordansimsmith.immersiontracker.client.UpdateShowResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Module
@SuppressWarnings("UnnecessarilyVisible")
@NullMarked
public class ImmersionTrackerServerModule {
  @Provides
  @Singleton
  public ImmersionTrackerService immersionTrackerService(
      DynamoDbTable<ImmersionTrackerItem> table,
      Clock clock,
      TvdbClient tvdbClient,
      TmdbClient tmdbClient,
      YoutubeClient youtubeClient,
      SpotifyClient spotifyClient) {
    var getProgress = new GetProgressService(table, clock);
    var findShows = new FindShowsService(table);
    var syncEpisodes = new SyncEpisodesService(table, clock);
    var syncMovies = new SyncMoviesService(table, clock, tmdbClient);
    var syncYoutube = new SyncYoutubeService(table, clock, youtubeClient);
    var syncSpotify = new SyncSpotifyService(table, clock, spotifyClient);
    var updateShow = new UpdateShowService(table, tvdbClient);
    return new ImmersionTrackerService() {
      @Override
      public GetProgressResponse getProgress(RequestContext ctx, GetProgressRequest request) {
        return getProgress.getProgress(ctx, request);
      }

      @Override
      public FindShowsResponse findShows(RequestContext ctx, FindShowsRequest request) {
        return findShows.findShows(ctx, request);
      }

      @Override
      public SyncEpisodesResponse syncEpisodes(RequestContext ctx, SyncEpisodesRequest request) {
        return syncEpisodes.syncEpisodes(ctx, request);
      }

      @Override
      public SyncMoviesResponse syncMovies(RequestContext ctx, SyncMoviesRequest request) {
        return syncMovies.syncMovies(ctx, request);
      }

      @Override
      public SyncYoutubeResponse syncYoutube(RequestContext ctx, SyncYoutubeRequest request) {
        return syncYoutube.syncYoutube(ctx, request);
      }

      @Override
      public SyncSpotifyResponse syncSpotify(RequestContext ctx, SyncSpotifyRequest request) {
        return syncSpotify.syncSpotify(ctx, request);
      }

      @Override
      public UpdateShowResponse updateShow(RequestContext ctx, UpdateShowRequest request) {
        return updateShow.updateShow(ctx, request);
      }
    };
  }
}
