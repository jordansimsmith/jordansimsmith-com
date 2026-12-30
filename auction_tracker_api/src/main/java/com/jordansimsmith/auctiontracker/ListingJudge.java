package com.jordansimsmith.auctiontracker;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ListingJudge {
  boolean judge(SearchFactory.Judge judge, String title, String description);
}
