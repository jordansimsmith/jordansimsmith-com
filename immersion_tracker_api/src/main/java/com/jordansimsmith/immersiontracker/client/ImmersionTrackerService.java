package com.jordansimsmith.immersiontracker.client;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;

public interface ImmersionTrackerService {
  FindShowsResponse findShows(RequestContext ctx, FindShowsRequest request) throws ServiceException;
}
