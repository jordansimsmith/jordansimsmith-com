package com.jordansimsmith.tcginventory.imports.server;

import org.jspecify.annotations.Nullable;

public record AppraisalResult(
    Decision decision, @Nullable String notes, @Nullable String cardId, @Nullable Integer setId) {
  public enum Decision {
    RESOLVED,
    REVIEW
  }
}
