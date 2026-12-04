package com.jordansimsmith.tcginventory.sifts.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.CreateSiftResponse;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsRequest;
import com.jordansimsmith.tcginventory.sifts.client.FindSiftsResponse;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftRequest;
import com.jordansimsmith.tcginventory.sifts.client.GetSiftResponse;
import com.jordansimsmith.tcginventory.sifts.client.SiftService;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Module
public class SiftsModule {
  @Provides
  @Singleton
  SiftReadRepository siftReadRepository(
      DynamoDbEnhancedClient dynamoDbEnhancedClient,
      @Named("tcgInventoryTableName") String tableName) {
    var siftTable = dynamoDbEnhancedClient.table(tableName, TableSchema.fromBean(SiftItem.class));
    var siftRowTable =
        dynamoDbEnhancedClient.table(tableName, TableSchema.fromBean(SiftRowItem.class));
    var createSiftOperationTable =
        dynamoDbEnhancedClient.table(
            tableName, TableSchema.fromBean(CreateSiftOperationItem.class));
    return new SiftReadRepository(siftTable, siftRowTable, createSiftOperationTable);
  }

  @Provides
  @Singleton
  SiftMutationRepository siftMutationRepository(
      DynamoDbClient dynamoDbClient, @Named("tcgInventoryTableName") String tableName) {
    return new SiftMutationRepository(dynamoDbClient, tableName);
  }

  @Provides
  @Singleton
  SiftService siftService(
      SiftReadRepository siftReadRepository,
      SiftMutationRepository siftMutationRepository,
      GamesService gamesService,
      CatalogService catalogService,
      ObjectMapper objectMapper,
      Clock clock,
      UlidGenerator ulidGenerator) {
    var createSiftService =
        new CreateSiftService(
            siftReadRepository,
            siftMutationRepository,
            gamesService,
            new ManaBoxCsvParser(),
            clock,
            ulidGenerator);
    var findSiftsService = new FindSiftsService(siftReadRepository, objectMapper);
    var getSiftService = new GetSiftService(siftReadRepository, catalogService);
    return new SiftService() {
      @Override
      public CreateSiftResponse createSift(RequestContext ctx, CreateSiftRequest request)
          throws ServiceException {
        return createSiftService.createSift(ctx, request);
      }

      @Override
      public FindSiftsResponse findSifts(RequestContext ctx, FindSiftsRequest request)
          throws ServiceException {
        return findSiftsService.findSifts(ctx, request);
      }

      @Override
      public GetSiftResponse getSift(RequestContext ctx, GetSiftRequest request)
          throws ServiceException {
        return getSiftService.getSift(ctx, request);
      }
    };
  }
}
