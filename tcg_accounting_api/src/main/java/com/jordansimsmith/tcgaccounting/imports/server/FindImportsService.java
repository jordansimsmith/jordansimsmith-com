package com.jordansimsmith.tcgaccounting.imports.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.dynamodb.Continuations;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.ImportStatus;
import com.jordansimsmith.tcgaccounting.imports.client.ImportSummary;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class FindImportsService {
  private final ImportsRepository repository;
  private final ObjectMapper mapper;

  public FindImportsService(ImportsRepository repository, ObjectMapper mapper) {
    this.repository = repository;
    this.mapper = mapper;
  }

  public FindImportsResponse findImports(RequestContext ctx, FindImportsRequest request)
      throws ServiceException {
    var limit = request.limit() == null ? 20 : request.limit();
    if (limit < 1 || limit > 100) {
      throw new BadRequestException("Limit must be between 1 and 100");
    }
    var exclusiveStartKey = Continuations.decode(request.continuation(), mapper);
    var page = repository.findImports(ctx.user(), limit, exclusiveStartKey);
    var summaries =
        page.items().stream()
            .map(
                item ->
                    new ImportSummary(
                        item.getImportId(),
                        item.getFilename(),
                        ImportStatus.valueOf(item.getStatus().toUpperCase(Locale.ROOT)),
                        item.getCreatedAt(),
                        item.getUpdatedAt()))
            .toList();
    var settings = repository.getSettings(ctx.user());
    return new FindImportsResponse(
        summaries,
        settings == null ? null : settings.getActiveImportId(),
        Continuations.encode(page.lastEvaluatedKey(), mapper));
  }
}
