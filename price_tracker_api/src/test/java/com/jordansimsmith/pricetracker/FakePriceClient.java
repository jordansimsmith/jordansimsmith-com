package com.jordansimsmith.pricetracker;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class FakePriceClient implements PriceClient {
  private final Map<URI, Double> prices = new HashMap<>();

  @Override
  @Nullable
  public Double getPrice(URI url) {
    return prices.get(url);
  }

  public void setPrice(URI url, Double price) {
    prices.put(url, price);
  }

  public void reset() {
    prices.clear();
  }
}
