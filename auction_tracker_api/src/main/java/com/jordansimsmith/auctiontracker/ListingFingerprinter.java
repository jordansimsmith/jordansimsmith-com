package com.jordansimsmith.auctiontracker;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ListingFingerprinter {
  String create(TradeMeClient.TradeMeItem item);
}
