package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ConflictException extends ServiceException {
  public ConflictException(String message) {
    super(message);
  }

  public ConflictException(String message, Throwable cause) {
    super(message, cause);
  }
}
