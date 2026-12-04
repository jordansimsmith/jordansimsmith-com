package com.jordansimsmith.tcginventory.sifts.server;

import javax.annotation.Nullable;

public record ParsedSiftRow(
    int position,
    String name,
    String setCode,
    String setName,
    String collectorNumber,
    String finish,
    String externalId,
    @Nullable String purchasePrice) {}
