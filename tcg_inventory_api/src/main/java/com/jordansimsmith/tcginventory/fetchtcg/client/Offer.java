package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Offer(
    @JsonProperty("id") long id,
    @JsonProperty("status") @Nullable String status,
    @JsonProperty("confirmed_payment_received") @Nullable Boolean confirmedPaymentReceived,
    @JsonProperty("accepted_at") @Nullable String acceptedAt,
    @JsonProperty("delivery_mode") @Nullable String deliveryMode,
    @JsonProperty("buyer_name") @Nullable String buyerName,
    @JsonProperty("delivery_instructions") @Nullable String deliveryInstructions,
    @JsonProperty("shipping_option") @Nullable ShippingOption shippingOption,
    @JsonProperty("total_offer_price") @Nullable BigDecimal totalOfferPrice,
    @JsonProperty("items") @Nullable List<OfferItem> items) {}
