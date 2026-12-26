package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum TrackingCarrier {
  @JsonProperty("nz_post")
  NZ_POST,
  @JsonProperty("other")
  OTHER
}
