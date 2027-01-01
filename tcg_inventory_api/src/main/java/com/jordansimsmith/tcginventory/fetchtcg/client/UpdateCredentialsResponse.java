package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record UpdateCredentialsResponse(
    @JsonProperty("seller_username") String sellerUsername,
    @JsonProperty("credentials_updated_at") long credentialsUpdatedAt) {}
