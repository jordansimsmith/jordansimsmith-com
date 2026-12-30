package com.jordansimsmith.tcginventory.pricing.server;

import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.tcginventory.fetchtcg.client.FetchTcgService;
import com.jordansimsmith.tcginventory.fetchtcg.client.FindCardListingsRequest;
import com.jordansimsmith.tcginventory.inventory.client.Condition;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public class CompetitorPricing {
  private final FetchTcgService fetchTcgService;

  public CompetitorPricing(FetchTcgService fetchTcgService) {
    this.fetchTcgService = fetchTcgService;
  }

  @Nullable
  public BigDecimal getLowestCompetitorPrice(
      RequestContext ctx, String cardId, Condition condition, String sellerUsername)
      throws ServiceException {
    BigDecimal lowestPrice = null;
    String continuation = null;
    do {
      var response =
          fetchTcgService.findCardListings(
              ctx, new FindCardListingsRequest(cardId, 100, continuation));
      for (var listing : response.listings()) {
        // listing details can disclose a different language than the catalog card.
        if (listing.details() != null && !listing.details().isBlank()) {
          continue;
        }
        if (sellerUsername.equals(listing.sellerUsername())) {
          continue;
        }

        var listingCondition = fromFetchTcg(listing.condition());
        if (listingCondition == null || listingCondition.ordinal() > condition.ordinal()) {
          continue;
        }
        var price = listing.listedPrice();
        lowestPrice = lowestPrice == null ? price : lowestPrice.min(price);
      }
      continuation = response.nextContinuation();
    } while (continuation != null);

    return lowestPrice;
  }

  private Condition fromFetchTcg(String condition) {
    if (condition == null) {
      return null;
    }
    return switch (condition) {
      case "raw-nm" -> Condition.NM;
      case "raw-lp" -> Condition.LP;
      case "raw-mp" -> Condition.MP;
      case "raw-hp" -> Condition.HP;
      case "raw-d" -> Condition.DMG;
      default -> null;
    };
  }
}
