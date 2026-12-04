package com.jordansimsmith.tcginventory.sifts.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GetSiftRequest(@JsonProperty("sift_id") String siftId) {}
