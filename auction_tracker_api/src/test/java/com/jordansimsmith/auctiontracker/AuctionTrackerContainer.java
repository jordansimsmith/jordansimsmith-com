package com.jordansimsmith.auctiontracker;

import com.jordansimsmith.localstack.LocalStackContainer;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class AuctionTrackerContainer extends LocalStackContainer<AuctionTrackerContainer> {
  public AuctionTrackerContainer() {
    super("test.properties", "auctiontracker.image.name", "auctiontracker.image.loader");
  }
}
