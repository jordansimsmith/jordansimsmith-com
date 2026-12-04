package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateSiftResponse(@JsonProperty("sift_id") String siftId) {}
