package com.jordansimsmith.tcginventory.inventory.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;

public record GetSkuResponse(
    @JsonProperty("sku") Sku sku, @JsonProperty("image_urls") ImageUrls imageUrls) {}
