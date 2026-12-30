package com.jordansimsmith.llm;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record LlmRequest(
    String model,
    @Nullable String reasoningEffort,
    boolean jsonResponse,
    List<LlmMessage> messages) {}
