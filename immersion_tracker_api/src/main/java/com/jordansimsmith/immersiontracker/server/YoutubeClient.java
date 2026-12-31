package com.jordansimsmith.immersiontracker.server;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface YoutubeClient {
  record Video(String id, String title, String channelId, String channelTitle, Duration duration) {}

  record Channel(String id, String title, @Nullable String artworkUrl) {}

  Video getVideo(String videoId);

  Channel getChannel(String channelId);
}
