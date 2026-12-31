package com.jordansimsmith.immersiontracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.DynamoDbModule;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.http.RequestContextModule;
import com.jordansimsmith.immersiontracker.client.ImmersionTrackerService;
import com.jordansimsmith.immersiontracker.server.ImmersionTrackerItem;
import com.jordansimsmith.immersiontracker.server.ImmersionTrackerServerModule;
import com.jordansimsmith.immersiontracker.server.SpotifyClient;
import com.jordansimsmith.immersiontracker.server.TmdbClient;
import com.jordansimsmith.immersiontracker.server.TvdbClient;
import com.jordansimsmith.immersiontracker.server.YoutubeClient;
import com.jordansimsmith.json.ObjectMapperModule;
import com.jordansimsmith.secrets.Secrets;
import com.jordansimsmith.secrets.SecretsModule;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.time.ClockModule;
import dagger.Component;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@Singleton
@Component(
    modules = {
      ClockModule.class,
      SecretsModule.class,
      ObjectMapperModule.class,
      DynamoDbModule.class,
      RequestContextModule.class,
      ImmersionTrackerServerModule.class,
      ImmersionTrackerModule.class
    })
@NullMarked
public interface ImmersionTrackerFactory {
  ImmersionTrackerService immersionTrackerService();

  Clock clock();

  Secrets secrets();

  ObjectMapper objectMapper();

  RequestContextFactory requestContextFactory();

  HttpResponseFactory httpResponseFactory();

  DynamoDbTable<ImmersionTrackerItem> immersionTrackerTable();

  TvdbClient tvdbClient();

  TmdbClient tmdbClient();

  YoutubeClient youtubeClient();

  SpotifyClient spotifyClient();

  static ImmersionTrackerFactory create() {
    return DaggerImmersionTrackerFactory.create();
  }
}
