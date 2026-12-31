package com.jordansimsmith.tcgaccounting.imports.client;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ImportsService {
  CreateImportResponse createImport(RequestContext ctx, CreateImportRequest request)
      throws ServiceException;

  FindImportsResponse findImports(RequestContext ctx, FindImportsRequest request)
      throws ServiceException;

  GetImportResponse getImport(RequestContext ctx, GetImportRequest request) throws ServiceException;

  FindImportRowsResponse findImportRows(RequestContext ctx, FindImportRowsRequest request)
      throws ServiceException;
}
