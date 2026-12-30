package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ForbiddenException extends ServiceException {
  public ForbiddenException(String message) {
    super(message);
  }

  public ForbiddenException(String message, Throwable cause) {
    super(message, cause);
  }
}
