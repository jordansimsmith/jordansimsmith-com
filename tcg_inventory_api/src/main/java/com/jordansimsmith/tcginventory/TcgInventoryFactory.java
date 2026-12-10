package com.jordansimsmith.tcginventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.http.HttpResponseFactory;
import com.jordansimsmith.http.RequestContextFactory;
import com.jordansimsmith.tcginventory.catalog.client.CatalogService;
import com.jordansimsmith.tcginventory.catalog.server.CatalogRefreshMessageHandler;
import com.jordansimsmith.tcginventory.catalog.server.FetchTcgCatalogRefreshMessageHandler;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.games.client.GamesService;
import com.jordansimsmith.tcginventory.imports.client.ImportService;
import com.jordansimsmith.tcginventory.imports.server.AppraisalMessageHandler;
import com.jordansimsmith.tcginventory.imports.server.ImportConfirmationMessageHandler;
import com.jordansimsmith.tcginventory.inventory.client.InventoryService;
import com.jordansimsmith.tcginventory.listings.client.ListingService;
import com.jordansimsmith.tcginventory.orders.client.OrderService;
import com.jordansimsmith.tcginventory.orders.server.FulfillmentMessageHandler;
import com.jordansimsmith.tcginventory.photos.client.PhotosService;
import com.jordansimsmith.tcginventory.pricing.client.PricingService;
import com.jordansimsmith.tcginventory.pricing.server.RepricingMessageHandler;
import com.jordansimsmith.tcginventory.publish.client.PublishService;
import com.jordansimsmith.tcginventory.publish.server.PublishMessageHandler;
import com.jordansimsmith.tcginventory.reports.client.ReportService;
import com.jordansimsmith.tcginventory.reports.server.ReportMessageHandler;
import com.jordansimsmith.tcginventory.scans.client.ScanService;
import com.jordansimsmith.tcginventory.scans.server.ScanConfirmationMessageHandler;
import com.jordansimsmith.tcginventory.sifts.client.SiftService;
import com.jordansimsmith.time.Clock;
import com.jordansimsmith.ulid.UlidGenerator;
import dagger.Component;
import javax.inject.Singleton;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.sqs.SqsClient;

@Singleton
@Component(modules = TcgInventoryModule.class)
public interface TcgInventoryFactory {
  ObjectMapper objectMapper();

  Clock clock();

  RequestContextFactory requestContextFactory();

  HttpResponseFactory httpResponseFactory();

  DynamoDbEnhancedClient dynamoDbEnhancedClient();

  DynamoDbClient dynamoDbClient();

  SqsClient sqsClient();

  UlidGenerator ulidGenerator();

  FetchTcgService fetchTcgService();

  GamesService gamesService();

  CatalogService catalogService();

  CatalogRefreshMessageHandler catalogRefreshMessageHandler();

  FetchTcgCatalogRefreshMessageHandler fetchTcgCatalogRefreshMessageHandler();

  ScanService scanService();

  ScanConfirmationMessageHandler scanConfirmationMessageHandler();

  PricingService pricingService();

  RepricingMessageHandler repricingMessageHandler();

  InventoryService inventoryService();

  ImportService importService();

  SiftService siftService();

  AppraisalMessageHandler appraisalMessageHandler();

  ImportConfirmationMessageHandler importConfirmationMessageHandler();

  ListingService listingService();

  OrderService orderService();

  FulfillmentMessageHandler fulfillmentMessageHandler();

  PhotosService photosService();

  ReportService reportService();

  ReportMessageHandler reportMessageHandler();

  PublishService publishService();

  PublishMessageHandler publishMessageHandler();

  S3Client s3Client();

  S3Presigner s3Presigner();

  static TcgInventoryFactory create() {
    return DaggerTcgInventoryFactory.create();
  }
}
