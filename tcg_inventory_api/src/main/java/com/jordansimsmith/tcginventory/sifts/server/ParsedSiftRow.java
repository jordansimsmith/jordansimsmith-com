package com.jordansimsmith.tcginventory.sifts.server;

import org.jspecify.annotations.Nullable;

public record ParsedSiftRow(
    int position,
    String name,
    String setCode,
    String setName,
    String collectorNumber,
    String finish,
    String externalId,
    @Nullable String purchasePrice) {}
