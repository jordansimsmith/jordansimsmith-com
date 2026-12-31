package com.jordansimsmith.tcginventory.catalog.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.queue.QueueClient;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardAlternativesResponse;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardImagesResponse;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.FindCardsResponse;
import com.jordansimsmith.tcginventory.catalog.client.GetCardRequest;
import com.jordansimsmith.tcginventory.catalog.client.GetCardResponse;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsRequest;
import com.jordansimsmith.tcginventory.catalog.client.SearchCardsResponse;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.time.Clock;
import dagger.Module;
import dagger.Provides;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;

@Module
@NullMarked
public class CatalogModule {
  @Provides
  @Singleton
  CatalogRefreshMessageHandler catalogRefreshMessageHandler(
      CatalogSnapshotStore store,
      CatalogRepository repository,
      Clock clock,
      QueueClient<CatalogRefreshMessage> queue,
      FetchTcgService fetchTcg,
      GamesService games) {
    return new CatalogRefreshMessageHandler(
        fetchTcg, games, new FetchTcgCatalogNormalizer(), store, repository, queue, clock);
  }

  @Provides
  @Singleton
  CatalogService catalogService(
      GamesService gamesService,
      CatalogRepository repository,
      CatalogSnapshotStore store,
      Clock clock) {
    var snapshotLookup =
        new CatalogSnapshotPrintingLookup(new CatalogSnapshotReader(repository, store, clock));
    var findCardImagesService = new FindCardImagesService(gamesService, snapshotLookup);
    var getCardService = new GetCardService(gamesService, snapshotLookup);
    var findCardsService = new FindCardsService(gamesService, snapshotLookup);
    var searchCardsService = new SearchCardsService(gamesService, snapshotLookup);
    var findCardAlternativesService = new FindCardAlternativesService(gamesService, snapshotLookup);
    return new CatalogService() {
      @Override
      public GetCardResponse getCard(RequestContext ctx, GetCardRequest request)
          throws ServiceException {
        return getCardService.getCard(ctx, request);
      }

      @Override
      public FindCardImagesResponse findCardImages(
          RequestContext ctx, FindCardImagesRequest request) throws ServiceException {
        return findCardImagesService.findCardImages(ctx, request);
      }

      @Override
      public FindCardsResponse findCards(RequestContext ctx, FindCardsRequest request)
          throws ServiceException {
        return findCardsService.findCards(ctx, request);
      }

      @Override
      public SearchCardsResponse searchCards(RequestContext ctx, SearchCardsRequest request)
          throws ServiceException {
        return searchCardsService.searchCards(ctx, request);
      }

      @Override
      public FindCardAlternativesResponse findCardAlternatives(
          RequestContext ctx, FindCardAlternativesRequest request) throws ServiceException {
        return findCardAlternativesService.findCardAlternatives(ctx, request);
      }
    };
  }

  @Provides
  @Singleton
  CatalogRepository catalogRepository(
      DynamoDbEnhancedClient enhancedClient,
      DynamoDbClient dynamoDbClient,
      @Named("tcgInventoryTableName") String tableName) {
    var table = enhancedClient.table(tableName, TableSchema.fromBean(CatalogSnapshotItem.class));
    return new CatalogRepository(table, dynamoDbClient);
  }

  @Provides
  @Singleton
  CatalogSnapshotStore catalogSnapshotStore(
      S3Client s3,
      @Named("catalogSnapshotBucket") String bucket,
      CatalogRepository repository,
      ObjectMapper objectMapper) {
    return new CatalogSnapshotStore(s3, bucket, repository, new CatalogSnapshotCodec(objectMapper));
  }
}
