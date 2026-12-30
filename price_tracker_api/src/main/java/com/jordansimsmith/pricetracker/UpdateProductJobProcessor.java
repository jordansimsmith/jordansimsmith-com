package com.jordansimsmith.pricetracker;

import com.jordansimsmith.time.Clock;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;

@NullMarked
public class UpdateProductJobProcessor {
  private final Clock clock;
  private final PriceClient priceClient;
  private final ProductsFactory productsFactory;
  private final DynamoDbTable<PriceTrackerItem> priceTrackerTable;

  public UpdateProductJobProcessor(
      Clock clock,
      PriceClient priceClient,
      ProductsFactory productsFactory,
      DynamoDbTable<PriceTrackerItem> priceTrackerTable) {
    this.clock = clock;
    this.priceClient = priceClient;
    this.productsFactory = productsFactory;
    this.priceTrackerTable = priceTrackerTable;
  }

  public void process(@Nullable String productId) {
    if (productId == null) {
      throw new IllegalArgumentException("job message is missing product_id");
    }
    var product = productsFactory.getProduct(productId);
    var price = priceClient.getPrice(product.url());
    if (price == null) {
      return;
    }

    priceTrackerTable.putItem(
        PriceTrackerItem.create(product.url().toString(), product.name(), clock.now(), price));
  }
}
