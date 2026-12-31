package com.jordansimsmith.tcginventory.games.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum Language {
  @JsonProperty("en")
  ENGLISH("en"),
  @JsonProperty("ja")
  JAPANESE("ja"),
  @JsonProperty("zh-Hans")
  SIMPLIFIED_CHINESE("zh-Hans");

  private final String code;

  Language(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }
}
