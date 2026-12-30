package com.jordansimsmith.llm;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record LlmResponse(String content, long inputTokens, long outputTokens) {}
