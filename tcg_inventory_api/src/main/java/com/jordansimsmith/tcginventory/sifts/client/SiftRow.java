package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jordansimsmith.tcginventory.catalog.client.ImageUrls;
import org.jspecify.annotations.Nullable;

public record SiftRow(
    @JsonProperty("position") int position,
    @JsonProperty("name") String name,
    @JsonProperty("set_code") String setCode,
    @JsonProperty("set_name") String setName,
    @JsonProperty("collector_number") String collectorNumber,
    @JsonProperty("finish") String finish,
    @JsonProperty("external_id") String externalId,
    @JsonProperty("purchase_price") @Nullable String purchasePrice,
    @JsonProperty("image_urls") ImageUrls imageUrls) {}
