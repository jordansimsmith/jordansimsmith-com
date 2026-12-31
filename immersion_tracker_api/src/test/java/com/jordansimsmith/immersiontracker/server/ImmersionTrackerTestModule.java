package com.jordansimsmith.immersiontracker.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import dagger.Module;
import dagger.Provides;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class ImmersionTrackerTestModule {
  @Provides
  @Singleton
  HttpResponseFactory httpResponseFactory(ObjectMapper objectMapper) {
    return new HttpResponseFactory.Builder(objectMapper)
        .withAllowedOrigin("https://immersion-tracker.jordansimsmith.com")
        .build();
  }

  @Provides
  @Singleton
  DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(ImmersionTrackerItem.class);
    return dynamoDbEnhancedClient.table("immersion_tracker", schema);
  }

  @Provides
  @Singleton
  FakeTvdbClient fakeTvdbClient() {
    return new FakeTvdbClient();
  }

  @Provides
  @Singleton
  TvdbClient tvdbClient(FakeTvdbClient fakeTvdbClient) {
    return fakeTvdbClient;
  }

  @Provides
  @Singleton
  FakeTmdbClient fakeTmdbClient() {
    return new FakeTmdbClient();
  }

  @Provides
  @Singleton
  TmdbClient tmdbClient(FakeTmdbClient fakeTmdbClient) {
    return fakeTmdbClient;
  }

  @Provides
  @Singleton
  FakeYoutubeClient fakeYoutubeClient() {
    return new FakeYoutubeClient();
  }

  @Provides
  @Singleton
  YoutubeClient youtubeClient(FakeYoutubeClient fakeYoutubeClient) {
    return fakeYoutubeClient;
  }

  @Provides
  @Singleton
  FakeSpotifyClient fakeSpotifyClient() {
    return new FakeSpotifyClient();
  }

  @Provides
  @Singleton
  SpotifyClient spotifyClient(FakeSpotifyClient fakeSpotifyClient) {
    return fakeSpotifyClient;
  }
}
