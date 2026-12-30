package com.jordansimsmith.llm;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface LlmClient {
  LlmResponse complete(LlmRequest request);
}
