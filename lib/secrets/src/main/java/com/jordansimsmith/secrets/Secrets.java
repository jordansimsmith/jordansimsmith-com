package com.jordansimsmith.secrets;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Secrets {
  String get(String name);

  void put(String name, String value);
}
