package com.jordansimsmith.tcginventory.sifts.client;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;

public interface SiftService {
  CreateSiftResponse createSift(RequestContext ctx, CreateSiftRequest request)
      throws ServiceException;

  FindSiftsResponse findSifts(RequestContext ctx, FindSiftsRequest request) throws ServiceException;

  GetSiftResponse getSift(RequestContext ctx, GetSiftRequest request) throws ServiceException;
}
