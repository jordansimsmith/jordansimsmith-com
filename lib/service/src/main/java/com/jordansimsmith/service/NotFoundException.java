package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class NotFoundException extends ServiceException {
  public NotFoundException(String message) {
    super(message);
  }

  public NotFoundException(String message, Throwable cause) {
    super(message, cause);
  }
}
