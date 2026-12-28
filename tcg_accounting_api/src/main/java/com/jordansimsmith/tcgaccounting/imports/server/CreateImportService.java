package com.jordansimsmith.tcgaccounting.imports.server;

import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportResponse;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import java.nio.charset.StandardCharsets;

public class CreateImportService {
  private final ImportsRepository repository;
  private final ImportSourceStore sources;
  private final QueueClient<ImportMessage> queue;
  private final UlidGenerator ids;
  private final Clock clock;

  public CreateImportService(
      ImportsRepository repository,
      ImportSourceStore sources,
      QueueClient<ImportMessage> queue,
      UlidGenerator ids,
      Clock clock) {
    this.repository = repository;
    this.sources = sources;
    this.queue = queue;
    this.ids = ids;
    this.clock = clock;
  }

  public CreateImportResponse createImport(RequestContext ctx, CreateImportRequest request)
      throws ServiceException {
    checkRequest(request);
    var source = request.csv().getBytes(StandardCharsets.UTF_8);
    var importId = ids.generate();
    var now = clock.now().getEpochSecond();
    var metadata =
        ImportItem.create(
            ctx.user(),
            importId,
            request.filename(),
            source.length,
            null,
            "uploading",
            null,
            null,
            null,
            null,
            0,
            now,
            now);
    var settings = repository.getSettings(ctx.user());
    if (settings == null) {
      throw new NotFoundException("Import settings not found");
    }
    settings.setActiveImportId(importId);
    repository.create(metadata, settings);
    sources.create(ctx.user(), importId, source);
    metadata.setStatus("queued");
    metadata.setUpdatedAt(clock.now().getEpochSecond());
    repository.updateStatus(metadata, "uploading");
    queue.send(
        new ImportMessage(ctx.user(), importId, ImportMessage.Type.PROCESS),
        ctx.user(),
        importId + "#process");
    return new CreateImportResponse(importId);
  }

  private void checkRequest(CreateImportRequest request) throws BadRequestException {
    if (request.filename() == null
        || request.filename().isBlank()
        || request.filename().length() > 255) {
      throw new BadRequestException("Filename is required and must be at most 255 characters");
    }
    if (request.csv() == null || request.csv().isEmpty()) {
      throw new BadRequestException("CSV body is required");
    }
    if (request.csv().getBytes(StandardCharsets.UTF_8).length
        > BankStatementCsvParser.DEFAULT_MAX_SOURCE_BYTES) {
      throw new BadRequestException("CSV must be at most 1 MiB");
    }
  }
}
