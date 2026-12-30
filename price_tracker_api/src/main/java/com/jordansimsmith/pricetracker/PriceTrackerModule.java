package com.jordansimsmith.pricetracker;

import dagger.Module;
import dagger.Provides;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import javax.inject.Named;
import javax.inject.Singleton;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Module
@NullMarked
public class PriceTrackerModule {
  @Provides
  @Singleton
  DynamoDbTable<PriceTrackerItem> priceTrackerTable(DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(PriceTrackerItem.class);
    return dynamoDbEnhancedClient.table("price_tracker", schema);
  }

  @Provides
  @Singleton
  DynamoDbTable<DigestCheckpointItem> digestCheckpointTable(
      DynamoDbEnhancedClient dynamoDbEnhancedClient) {
    var schema = TableSchema.fromBean(DigestCheckpointItem.class);
    return dynamoDbEnhancedClient.table("price_tracker", schema);
  }

  @Provides
  @Singleton
  @Named("chemistWarehouseBaseUri")
  URI chemistWarehouseBaseUri() {
    var chemistWarehouseBaseUrl = System.getenv("PRICE_TRACKER_CHEMIST_WAREHOUSE_BASE_URL");
    if (chemistWarehouseBaseUrl == null || chemistWarehouseBaseUrl.isBlank()) {
      chemistWarehouseBaseUrl = "https://www.chemistwarehouse.co.nz";
    }
    return URI.create(chemistWarehouseBaseUrl);
  }

  @Provides
  @Singleton
  @Named("nzProteinBaseUri")
  URI nzProteinBaseUri() {
    var nzProteinBaseUrl = System.getenv("PRICE_TRACKER_NZ_PROTEIN_BASE_URL");
    if (nzProteinBaseUrl == null || nzProteinBaseUrl.isBlank()) {
      nzProteinBaseUrl = "https://www.nzprotein.co.nz";
    }
    return URI.create(nzProteinBaseUrl);
  }

  @Provides
  @Singleton
  @Named("sportsfuelBaseUri")
  URI sportsfuelBaseUri() {
    var sportsfuelBaseUrl = System.getenv("PRICE_TRACKER_SPORTSFUEL_BASE_URL");
    if (sportsfuelBaseUrl == null || sportsfuelBaseUrl.isBlank()) {
      sportsfuelBaseUrl = "https://www.sportsfuel.co.nz";
    }
    return URI.create(sportsfuelBaseUrl);
  }

  @Provides
  @Singleton
  @Named("vivobarefootBaseUri")
  URI vivobarefootBaseUri() {
    var vivobarefootBaseUrl = System.getenv("PRICE_TRACKER_VIVOBAREFOOT_BASE_URL");
    if (vivobarefootBaseUrl == null || vivobarefootBaseUrl.isBlank()) {
      vivobarefootBaseUrl = "https://vivobarefoot.nz";
    }
    return URI.create(vivobarefootBaseUrl);
  }

  @Provides
  @Singleton
  PriceClient priceClient(
      @Named("chemistWarehouseBaseUri") URI chemistWarehouseBaseUri,
      @Named("nzProteinBaseUri") URI nzProteinBaseUri,
      @Named("sportsfuelBaseUri") URI sportsfuelBaseUri,
      @Named("vivobarefootBaseUri") URI vivobarefootBaseUri) {
    var extractors =
        Map.of(
            Objects.requireNonNull(chemistWarehouseBaseUri.getHost()),
            new ChemistWarehousePriceExtractor(),
            Objects.requireNonNull(nzProteinBaseUri.getHost()),
            new NzProteinPriceExtractor(),
            Objects.requireNonNull(sportsfuelBaseUri.getHost()),
            new SportsfuelPriceExtractor(),
            Objects.requireNonNull(vivobarefootBaseUri.getHost()),
            new VivobarefootPriceExtractor());

    return new JsoupPriceClient(extractors);
  }

  @Provides
  @Singleton
  ProductsFactory productsFactory(
      @Named("chemistWarehouseBaseUri") URI chemistWarehouseBaseUri,
      @Named("nzProteinBaseUri") URI nzProteinBaseUri,
      @Named("sportsfuelBaseUri") URI sportsfuelBaseUri,
      @Named("vivobarefootBaseUri") URI vivobarefootBaseUri) {
    return new ProductsFactoryImpl(
        chemistWarehouseBaseUri, nzProteinBaseUri, sportsfuelBaseUri, vivobarefootBaseUri);
  }
}
