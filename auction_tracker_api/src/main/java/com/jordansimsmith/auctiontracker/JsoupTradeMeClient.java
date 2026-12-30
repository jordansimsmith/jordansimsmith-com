package com.jordansimsmith.auctiontracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.annotations.VisibleForTesting;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NullMarked
public class JsoupTradeMeClient implements TradeMeClient {
  private static final Logger LOGGER = LoggerFactory.getLogger(JsoupTradeMeClient.class);

  private final ObjectMapper objectMapper;

  public JsoupTradeMeClient(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public List<TradeMeItem> searchItems(
      URI baseUrl,
      String searchTerm,
      @Nullable Double minPrice,
      @Nullable Double maxPrice,
      SearchFactory.Condition condition,
      Predicate<String> shouldFetchItem) {
    try {
      return doSearchItems(baseUrl, searchTerm, minPrice, maxPrice, condition, shouldFetchItem);
    } catch (Exception e) {
      throw new RuntimeException("Failed to search items", e);
    }
  }

  private List<TradeMeItem> doSearchItems(
      URI baseUrl,
      String searchTerm,
      @Nullable Double minPrice,
      @Nullable Double maxPrice,
      SearchFactory.Condition condition,
      Predicate<String> shouldFetchItem)
      throws Exception {
    var searchUrl = buildSearchUrl(baseUrl, searchTerm, minPrice, maxPrice, condition);
    LOGGER.info("Searching {}", searchUrl);

    var searchPage = fetchDocument(searchUrl);
    var itemUrls = extractItemUrls(searchPage);

    // check for pagination and warn if more results exist
    var nextPageLinks = searchPage.select(".tm-search-results__pagination a:contains(Next)");
    if (!nextPageLinks.isEmpty()) {
      LOGGER.warn(
          "Pagination detected on search results page - only processing first page of results."
              + " Consider narrowing search criteria to fit results on one page.");
    }

    var items = new ArrayList<TradeMeItem>();
    for (var itemUrl : itemUrls) {
      if (!shouldFetchItem.test(stripQueryParams(itemUrl))) {
        continue;
      }

      Document itemPage;
      try {
        itemPage = fetchDocument(itemUrl);
      } catch (Exception e) {
        LOGGER.warn("Failed to fetch item details for {}: {}", itemUrl, e.getMessage());
        continue;
      }

      var item = parseItemPage(itemPage, itemUrl);
      if (item != null) {
        items.add(item);
      }
    }

    return items;
  }

  private HashSet<String> extractItemUrls(Document searchPage) {
    var itemUrls = new HashSet<String>();
    var listings = searchPage.select("a[href*='/listing/']");

    for (Element listing : listings) {
      var itemUrl = listing.attr("abs:href");
      if (!itemUrl.isEmpty()) {
        itemUrls.add(itemUrl);
      }
    }

    return itemUrls;
  }

  private String stripQueryParams(String url) throws URISyntaxException {
    var uri = new URI(url);
    return new URI(uri.getScheme(), uri.getAuthority(), uri.getPath(), null, null).toString();
  }

  @Nullable
  private TradeMeItem parseItemPage(Document itemPage, String url) throws Exception {
    // extract title using specific CSS selectors
    var titleElements =
        itemPage.select(
            "h1.tm-marketplace-buyer-options__listing_title,"
                + " h1.tm-marketplace-koru-listing__title");
    if (titleElements.isEmpty()) {
      throw new RuntimeException("Could not find title element on page: " + url);
    }
    var title = Objects.requireNonNull(titleElements.first()).text().trim();

    // check if reserve has been met - skip items with unmet reserves
    var reserveElements = itemPage.select(".tm-koru-auction__reserve-state");
    if (!reserveElements.isEmpty()
        && Objects.requireNonNull(reserveElements.first())
            .text()
            .trim()
            .contains("Reserve not met")) {
      LOGGER.info("Skipping item with unmet reserve: {}", url);
      return null;
    }

    // extract description from listing body
    var descriptionElements =
        itemPage.select(
            ".tm-marketplace-listing-body__container, .tm-marketplace-koru-listing__body");
    if (descriptionElements.isEmpty()) {
      throw new RuntimeException("Could not find description element on page: " + url);
    }

    var description =
        Objects.requireNonNull(descriptionElements.first())
            .text()
            .lines()
            .filter(line -> !line.trim().isEmpty())
            .collect(Collectors.joining("\n"));

    if (description.length() > 1000) {
      description = description.substring(0, 1000) + "...";
    }

    var path = Objects.requireNonNull(new URI(url).getPath());
    var listingId = path.substring(path.lastIndexOf('/') + 1);

    var stateElement = itemPage.selectFirst("script#frend-state[type=application/json]");
    if (stateElement == null) {
      throw new RuntimeException("Could not find valid seller price data on page: " + url);
    }

    var state = objectMapper.readTree(stateElement.data());
    var listing =
        state
            .path("NGRX_STATE")
            .path("listing")
            .path("cachedDetails")
            .path("entities")
            .path(listingId)
            .path("item");
    var sellerUsernameNode = listing.path("member").path("nickname");
    if (!sellerUsernameNode.isTextual() || sellerUsernameNode.textValue().isBlank()) {
      throw new RuntimeException("Could not find valid seller username on page: " + url);
    }
    var sellerUsername = sellerUsernameNode.textValue().trim();

    var startPriceNode = listing.get("startPrice");
    var buyNowPriceNode = listing.get("buyNowPrice");
    if (startPriceNode == null
        || !startPriceNode.isNumber()
        || (buyNowPriceNode != null && !buyNowPriceNode.isNull() && !buyNowPriceNode.isNumber())) {
      throw new RuntimeException("Could not find valid seller price data on page: " + url);
    }

    var startPrice = startPriceNode.decimalValue();
    var buyNowPrice =
        buyNowPriceNode == null || buyNowPriceNode.isNull() ? null : buyNowPriceNode.decimalValue();
    return new TradeMeItem(
        stripQueryParams(url), title, description, sellerUsername, startPrice, buyNowPrice);
  }

  private String buildSearchUrl(
      URI baseUrl,
      String searchTerm,
      @Nullable Double minPrice,
      @Nullable Double maxPrice,
      SearchFactory.Condition condition) {
    var url =
        baseUrl.toString()
            + "?search_string="
            + URLEncoder.encode(searchTerm, StandardCharsets.UTF_8);

    if (minPrice != null) {
      url += "&price_min=" + minPrice.intValue();
    }

    if (maxPrice != null) {
      url += "&price_max=" + maxPrice.intValue();
    }

    switch (condition) {
      case NEW -> url += "&condition=new";
      case USED -> url += "&condition=used";
      case ALL -> {}
    }

    url += "&sort_order=expirydesc";

    return url;
  }

  @Override
  public URI getSearchUrl(SearchFactory.Search search) {
    var urlString =
        buildSearchUrl(
            search.baseUrl(),
            search.searchTerm(),
            search.minPrice(),
            search.maxPrice(),
            search.condition());
    return URI.create(urlString);
  }

  @VisibleForTesting
  protected Document fetchDocument(String url) throws IOException {
    return Jsoup.connect(url)
        .header(
            "Accept",
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8")
        .header("Accept-Language", "en-GB,en;q=0.5")
        .header("Cache-Control", "no-cache")
        .header("Pragma", "no-cache")
        .header("Sec-Fetch-Dest", "document")
        .header("Sec-Fetch-Mode", "navigate")
        .header("Sec-Fetch-Site", "none")
        .header("Sec-Fetch-User", "?1")
        .header("Upgrade-Insecure-Requests", "1")
        .userAgent(
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko)"
                + " Chrome/138.0.0.0 Safari/537.36")
        .cookie("trademeclientid", "83c194f2-c94d-47d3-8e4e-08310a663c9b")
        .cookie("_gcl_au", "1.1.624413208.1751139594")
        .cookie("tm.FrEnd.browserSize", "1024")
        .timeout(30000)
        .get();
  }
}
