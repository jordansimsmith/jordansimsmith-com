package com.jordansimsmith.tcgaccounting.imports.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.queue.SqsQueueClient;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcgaccounting.accounts.client.AccountsService;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.CreateImportResponse;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportRowsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsRequest;
import com.jordansimsmith.tcgaccounting.imports.client.FindImportsResponse;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportRequest;
import com.jordansimsmith.tcgaccounting.imports.client.GetImportResponse;
import com.jordansimsmith.tcgaccounting.imports.client.ImportsService;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sqs.SqsClient;

@Module
@SuppressWarnings("UnnecessarilyVisible")
@NullMarked
public class ImportsModule {
  @Provides
  @Singleton
  public ImportsRepository importsRepository(
      DynamoDbClient client,
      DynamoDbEnhancedClient enhanced,
      @Named("tcgAccountingTableName") String table) {
    return new ImportsRepository(
        client,
        enhanced.table(table, TableSchema.fromBean(ImportItem.class)),
        enhanced.table(table, TableSchema.fromBean(ImportRowItem.class)),
        enhanced.table(table, TableSchema.fromBean(ImportSettingsItem.class)));
  }

  @Provides
  @Singleton
  public ImportSourceStore importSourceStore(S3Client client) {
    return new ImportSourceStore(client, "tcg-accounting-import-sources");
  }

  @Provides
  @Singleton
  public QueueClient<ImportMessage> importsQueue(SqsClient client, ObjectMapper mapper) {
    return SqsQueueClient.create(client, mapper, "tcg_accounting_imports.fifo");
  }

  @Provides
  @Singleton
  public ProcessImportMessageHandler processImportMessageHandler(
      ImportsRepository repository,
      ImportSourceStore sources,
      AccountsService accounts,
      Clock clock) {
    return new ProcessImportMessageHandler(
        repository,
        sources,
        accounts,
        new BankStatementCsvParser(
            BankStatementCsvParser.DEFAULT_MAX_SOURCE_BYTES,
            BankStatementCsvParser.DEFAULT_MAX_TRANSACTION_ROWS),
        clock);
  }

  @Provides
  @Singleton
  public ImportsService importsService(
      ImportsRepository repository,
      ImportSourceStore sources,
      QueueClient<ImportMessage> queue,
      UlidGenerator ids,
      Clock clock,
      ObjectMapper mapper) {
    var create = new CreateImportService(repository, sources, queue, ids, clock);
    var find = new FindImportsService(repository, mapper);
    var get = new GetImportService(repository);
    var rows = new FindImportRowsService(repository, mapper);
    return new ImportsService() {
      @Override
      public CreateImportResponse createImport(RequestContext ctx, CreateImportRequest request)
          throws ServiceException {
        return create.createImport(ctx, request);
      }

      @Override
      public FindImportsResponse findImports(RequestContext ctx, FindImportsRequest request)
          throws ServiceException {
        return find.findImports(ctx, request);
      }

      @Override
      public GetImportResponse getImport(RequestContext ctx, GetImportRequest request)
          throws ServiceException {
        return get.getImport(ctx, request);
      }

      @Override
      public FindImportRowsResponse findImportRows(
          RequestContext ctx, FindImportRowsRequest request) throws ServiceException {
        return rows.findImportRows(ctx, request);
      }
    };
  }
}
