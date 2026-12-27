package com.jordansimsmith.tcginventory.orders.server;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum OrderMessageType {
  @JsonProperty("confirm_pull")
  CONFIRM_PULL,
  @JsonProperty("fulfill")
  FULFILL
}
