package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.FindShowsResponse;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesRequest;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesResponse;
import com.jordansimsmith.immersiontracker.client.UpdateShowRequest;
import com.jordansimsmith.immersiontracker.client.UpdateShowResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Module
@SuppressWarnings("UnnecessarilyVisible")
public class ImmersionTrackerServerModule {
  @Provides
  @Singleton
  public ImmersionTrackerService immersionTrackerService(
      DynamoDbTable<ImmersionTrackerItem> table, Clock clock, TvdbClient tvdbClient) {
    var findShows = new FindShowsService(table);
    var syncEpisodes = new SyncEpisodesService(table, clock);
    var updateShow = new UpdateShowService(table, tvdbClient);
    return new ImmersionTrackerService() {
      @Override
      public FindShowsResponse findShows(RequestContext ctx, FindShowsRequest request) {
        return findShows.findShows(ctx, request);
      }

      @Override
      public SyncEpisodesResponse syncEpisodes(RequestContext ctx, SyncEpisodesRequest request) {
        return syncEpisodes.syncEpisodes(ctx, request);
      }

      @Override
      public UpdateShowResponse updateShow(RequestContext ctx, UpdateShowRequest request) {
        return updateShow.updateShow(ctx, request);
      }
    };
  }
}
