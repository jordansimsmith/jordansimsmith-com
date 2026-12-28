package com.jordansimsmith.tcgaccounting.imports.server;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ImportMessage(String user, @JsonProperty("import_id") String importId, Type type) {
  public enum Type {
    PROCESS
  }
}
