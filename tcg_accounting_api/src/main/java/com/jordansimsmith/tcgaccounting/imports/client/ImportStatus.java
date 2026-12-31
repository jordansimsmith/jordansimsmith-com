package com.jordansimsmith.tcgaccounting.imports.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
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
