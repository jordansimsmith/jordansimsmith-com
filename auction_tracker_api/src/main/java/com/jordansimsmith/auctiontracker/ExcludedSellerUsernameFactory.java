package com.jordansimsmith.auctiontracker;

import java.util.Set;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ExcludedSellerUsernameFactory {
  Set<String> findExcludedSellerUsernames();
}
