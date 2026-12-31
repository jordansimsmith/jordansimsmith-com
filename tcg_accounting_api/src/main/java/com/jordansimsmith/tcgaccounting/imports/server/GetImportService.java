package com.jordansimsmith.tcgaccounting.imports.server;

import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportResponse;
import com.jordansimsmith.tcgaccounting.imports.client.ImportStatus;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class GetImportService {
  private final ImportsRepository repository;

  public GetImportService(ImportsRepository repository) {
    this.repository = repository;
  }

  public GetImportResponse getImport(RequestContext ctx, GetImportRequest request)
      throws ServiceException {
    var item = repository.getImport(ctx.user(), request.importId());
    if (item == null) {
      throw new NotFoundException("Import not found");
    }
    return new GetImportResponse(
        item.getImportId(),
        item.getFilename(),
        item.getSourceByteCount(),
        item.getBankAccount(),
        ImportStatus.valueOf(item.getStatus().toUpperCase(Locale.ROOT)),
        item.getSourceRowCount(),
        item.getDuplicateRowCount(),
        item.getExcludedRowCount(),
        item.getNewRowCount(),
        item.getWrittenRowCount(),
        item.getCreatedAt(),
        item.getUpdatedAt());
  }
}
