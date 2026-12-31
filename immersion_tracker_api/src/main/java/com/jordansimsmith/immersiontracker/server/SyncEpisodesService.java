package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.SyncEpisodesRequest;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class SyncEpisodesService {
  private final DynamoDbTable<ImmersionTrackerItem> table;
  private final Clock clock;

  public SyncEpisodesService(DynamoDbTable<ImmersionTrackerItem> table, Clock clock) {
    this.table = table;
    this.clock = clock;
  }

  public SyncEpisodesResponse syncEpisodes(RequestContext ctx, SyncEpisodesRequest request) {
    var user = ctx.user();
    var now = clock.now();
    var episodesAdded = 0;
    for (var episode : request.episodes()) {
      var showKey =
          Key.builder()
              .partitionValue(ImmersionTrackerItem.formatPk(user))
              .sortValue(ImmersionTrackerItem.formatShowSk(episode.folderName()))
              .build();
      if (table.getItem(showKey) == null) {
        table.putItem(ImmersionTrackerItem.createShow(user, episode.folderName()));
      }
      var episodeKey =
          Key.builder()
              .partitionValue(ImmersionTrackerItem.formatPk(user))
              .sortValue(
                  ImmersionTrackerItem.formatEpisodeSk(episode.folderName(), episode.fileName()))
              .build();
      if (table.getItem(episodeKey) == null) {
        table.putItem(
            ImmersionTrackerItem.createEpisode(
                user, episode.folderName(), episode.fileName(), now));
        episodesAdded++;
      }
    }
    return new SyncEpisodesResponse(episodesAdded);
  }
}
