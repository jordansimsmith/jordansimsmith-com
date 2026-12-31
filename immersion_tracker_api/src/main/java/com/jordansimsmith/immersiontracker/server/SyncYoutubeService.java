package com.jordansimsmith.immersiontracker.server;

import com.jordansimsmith.immersiontracker.client.SyncYoutubeRequest;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeResponse;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.time.Clock;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@NullMarked
public class SyncYoutubeService {
  private final Clock clock;
  private final DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable;
  private final YoutubeClient youtubeClient;

  public SyncYoutubeService(
      DynamoDbTable<ImmersionTrackerItem> table, Clock clock, YoutubeClient youtubeClient) {
    this.immersionTrackerTable = table;
    this.clock = clock;
    this.youtubeClient = youtubeClient;
  }

  public SyncYoutubeResponse syncYoutube(RequestContext ctx, SyncYoutubeRequest request) {
    var user = ctx.user();

    var now = clock.now();
    var videosAdded = 0;

    for (var videoId : request.videoIds()) {
      var existingVideo =
          immersionTrackerTable.getItem(
              Key.builder()
                  .partitionValue(ImmersionTrackerItem.formatPk(user))
                  .sortValue(ImmersionTrackerItem.formatYoutubeVideoSk(videoId))
                  .build());

      if (existingVideo != null) {
        continue;
      }

      var video = youtubeClient.getVideo(videoId);
      var videoItem =
          ImmersionTrackerItem.createYoutubeVideo(
              user, video.channelId(), video.id(), video.title(), video.duration(), now);
      immersionTrackerTable.putItem(videoItem);
      videosAdded++;

      var existingChannel =
          immersionTrackerTable.getItem(
              Key.builder()
                  .partitionValue(ImmersionTrackerItem.formatPk(user))
                  .sortValue(ImmersionTrackerItem.formatYoutubeChannelSk(video.channelId()))
                  .build());

      if (existingChannel == null) {
        var channel = youtubeClient.getChannel(video.channelId());
        var channelItem =
            ImmersionTrackerItem.createYoutubeChannel(
                user, channel.id(), channel.title(), channel.artworkUrl());
        immersionTrackerTable.putItem(channelItem);
      }
    }

    return new SyncYoutubeResponse(videosAdded);
  }
}
