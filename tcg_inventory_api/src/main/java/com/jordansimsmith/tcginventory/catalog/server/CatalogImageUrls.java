package com.jordansimsmith.tcginventory.catalog.server;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import java.net.URLEncoder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class CatalogImageUrls {
  public static ImageUrls getScryfallImages(String externalId) {
    var imageUrl =
        "https://api.scryfall.com/cards/" + encode(externalId) + "?format=image&version=";
    return new ImageUrls(imageUrl + "small", imageUrl + "normal");
  }

  public static ImageUrls getTcgPlayerImages(String externalId) {
    var encodedExternalId = encode(externalId);
    return new ImageUrls(
        "https://tcgplayer-cdn.tcgplayer.com/product/" + encodedExternalId + "_200w.jpg",
        "https://tcgplayer-cdn.tcgplayer.com/product/" + encodedExternalId + "_in_1000x1000.jpg");
  }

  public static ImageUrls getSnapshotImages(CatalogSnapshot.Images images) {
    var front = images.front();
    return front == null ? new ImageUrls(null, null) : new ImageUrls(front.small(), front.large());
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, UTF_8).replace("+", "%20");
  }
}
