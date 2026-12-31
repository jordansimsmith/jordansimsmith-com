package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.SyncSpotifyRequest;
import com.jordansimsmith.immersiontracker.client.SyncSpotifyResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import java.util.HashSet;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

@NullMarked
public class SyncSpotifyService {
  private final Clock clock;
  private final DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private final SpotifyClient spotifyClient;

  public SyncSpotifyService(
      DynamoDbTable<ImmersionTrackerItem> table, Clock clock, SpotifyClient spotifyClient) {
    this.immersionTrackerTable = table;
    this.clock = clock;
    this.spotifyClient = spotifyClient;
  }

  public SyncSpotifyResponse syncSpotify(RequestContext ctx, SyncSpotifyRequest request) {
    var user = ctx.user();

    var backfill = Boolean.TRUE.equals(request.backfill());

    var now = clock.now();

    var existingEpisodeIds = new HashSet<String>();
    var existingShowIds = new HashSet<String>();
    var existingItems =
        immersionTrackerTable
            .query(
                QueryEnhancedRequest.builder()
                    .queryConditional(
                        QueryConditional.sortBeginsWith(
                            Key.builder()
                                .partitionValue(ImmersionTrackerItem.formatPk(user))
                                .sortValue("SPOTIFY")
                                .build()))
                    .build())
            .items();
    for (var item : existingItems) {
      var sk = item.getSk();
      if (sk.startsWith(ImmersionTrackerItem.SPOTIFYEPISODE_PREFIX)) {
        existingEpisodeIds.add(Objects.requireNonNull(item.getSpotifyEpisodeId()));
      } else if (sk.startsWith(ImmersionTrackerItem.SPOTIFYSHOW_PREFIX)) {
        existingShowIds.add(Objects.requireNonNull(item.getSpotifyShowId()));
      }
    }

    var episodesAdded = 0;

    for (var episodeId : request.episodeIds()) {
      if (!backfill && existingEpisodeIds.contains(episodeId)) {
        continue;
      }

      var target = spotifyClient.getEpisode(episodeId);

      if (existingShowIds.add(target.showId())) {
        immersionTrackerTable.putItem(
            ImmersionTrackerItem.createSpotifyShow(
                user, target.showId(), target.showName(), target.showArtworkUrl()));
      }

      if (existingEpisodeIds.add(target.id())) {
        immersionTrackerTable.putItem(
            ImmersionTrackerItem.createSpotifyEpisode(
                user, target.showId(), target.id(), target.title(), target.duration(), now));
        episodesAdded++;
      }

      if (!backfill) {
        continue;
      }

      var siblings = spotifyClient.findShowEpisodes(target.showId());
      for (var sibling : siblings) {
        if (sibling.releaseDate().isAfter(target.releaseDate())) {
          continue;
        }

        if (existingEpisodeIds.add(sibling.id())) {
          immersionTrackerTable.putItem(
              ImmersionTrackerItem.createSpotifyEpisode(
                  user, target.showId(), sibling.id(), sibling.title(), sibling.duration(), now));
          episodesAdded++;
        }
      }
    }

    return new SyncSpotifyResponse(episodesAdded);
  }
}
