package com.jordansimsmith.pricetracker;

import java.net.URI;
import java.util.List;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ProductsFactory {
  record Product(String id, URI url, String name) {}

  List<Product> findProducts();

  Product getProduct(String id);
}
