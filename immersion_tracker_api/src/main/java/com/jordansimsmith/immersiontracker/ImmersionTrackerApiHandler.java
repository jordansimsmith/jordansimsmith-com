package com.jordansimsmith.immersiontracker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.jordansimsmith.http.HttpHandler;
import com.jordansimsmith.immersiontracker.client.FindShowsRequest;
import com.jordansimsmith.immersiontracker.client.GetProgressRequest;
import com.jordansimsmith.immersiontracker.client.SyncEpisodesRequest;
import com.jordansimsmith.immersiontracker.client.SyncMoviesRequest;
import com.jordansimsmith.immersiontracker.client.SyncSpotifyRequest;
import com.jordansimsmith.immersiontracker.client.SyncYoutubeRequest;
import com.jordansimsmith.immersiontracker.client.UpdateShowRequest;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ImmersionTrackerApiHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private final HttpHandler handler;

  public ImmersionTrackerApiHandler() {
    this(ImmersionTrackerFactory.create());
  }

  public ImmersionTrackerApiHandler(ImmersionTrackerFactory factory) {
    handler =
        HttpHandler.builder(
                factory.objectMapper(),
                factory.requestContextFactory(),
                factory.httpResponseFactory())
            .get(
                "/progress",
                GetProgressRequest.class,
                factory.immersionTrackerService()::getProgress,
                200)
            .get(
                "/shows", FindShowsRequest.class, factory.immersionTrackerService()::findShows, 200)
            .post(
                "/sync",
                SyncEpisodesRequest.class,
                factory.immersionTrackerService()::syncEpisodes,
                200)
            .put(
                "/show",
                UpdateShowRequest.class,
                factory.immersionTrackerService()::updateShow,
                200)
            .post(
                "/syncmovies",
                SyncMoviesRequest.class,
                factory.immersionTrackerService()::syncMovies,
                200)
            .post(
                "/syncyoutube",
                SyncYoutubeRequest.class,
                factory.immersionTrackerService()::syncYoutube,
                200)
            .post(
                "/syncspotify",
                SyncSpotifyRequest.class,
                factory.immersionTrackerService()::syncSpotify,
                200)
            .build();
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    return handler.handleRequest(event, context);
  }
}
