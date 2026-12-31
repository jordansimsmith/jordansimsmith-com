package com.jordansimsmith.immersiontracker.client;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ImmersionTrackerService {
  FindShowsResponse findShows(RequestContext ctx, FindShowsRequest request) throws ServiceException;

  SyncEpisodesResponse syncEpisodes(RequestContext ctx, SyncEpisodesRequest request)
      throws ServiceException;

  UpdateShowResponse updateShow(RequestContext ctx, UpdateShowRequest request)
      throws ServiceException;

  SyncMoviesResponse syncMovies(RequestContext ctx, SyncMoviesRequest request)
      throws ServiceException;

  SyncYoutubeResponse syncYoutube(RequestContext ctx, SyncYoutubeRequest request)
      throws ServiceException;

  SyncSpotifyResponse syncSpotify(RequestContext ctx, SyncSpotifyRequest request)
      throws ServiceException;

  GetProgressResponse getProgress(RequestContext ctx, GetProgressRequest request)
      throws ServiceException;
}
