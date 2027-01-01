package com.jordansimsmith.tcginventory.fetchtcg.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum TrackingCarrier {
  @JsonProperty("nz_post")
  NZ_POST,
  @JsonProperty("other")
  OTHER
}
