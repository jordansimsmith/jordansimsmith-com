package com.jordansimsmith.tcgaccounting.imports.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.Continuations;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.ImportRow;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FindImportRowsService {
  private final ImportsRepository repository;
  private final ObjectMapper mapper;

  public FindImportRowsService(ImportsRepository repository, ObjectMapper mapper) {
    this.repository = repository;
    this.mapper = mapper;
  }

  public FindImportRowsResponse findImportRows(RequestContext ctx, FindImportRowsRequest request)
      throws ServiceException {
    var limit = request.limit() == null ? 20 : request.limit();
    if (limit < 1 || limit > 100) {
      throw new BadRequestException("Limit must be between 1 and 100");
    }
    var item = repository.getImport(ctx.user(), request.importId());
    if (item == null) {
      throw new NotFoundException("Import not found");
    }
    if (!item.getStatus().equals("review")) {
      throw new ConflictException("Import is still processing");
    }
    var exclusiveStartKey = Continuations.decode(request.continuation(), mapper);
    var page = repository.findImportRows(ctx.user(), request.importId(), limit, exclusiveStartKey);
    var rows = page.items().stream().map(FindImportRowsService::toImportRow).toList();
    return new FindImportRowsResponse(rows, Continuations.encode(page.lastEvaluatedKey(), mapper));
  }

  private static ImportRow toImportRow(ImportRowItem item) {
    return new ImportRow(
        item.getRowId(),
        item.getSourceRowNumber(),
        item.getBankTransactionId(),
        item.getDate(),
        item.getFinancialYear(),
        item.getTransactionType(),
        item.getChequeNumber(),
        item.getPayee(),
        item.getMemo(),
        item.getAmount(),
        item.getCategory(),
        item.getVersion());
  }
}
