package com.jordansimsmith.prompts;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PromptRegistry {
  String get(String name);
}
