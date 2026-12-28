package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum ImportStatus {
  @JsonProperty("uploading")
  UPLOADING,
  @JsonProperty("queued")
  QUEUED,
  @JsonProperty("processing")
  PROCESSING,
  @JsonProperty("review")
  REVIEW
}
