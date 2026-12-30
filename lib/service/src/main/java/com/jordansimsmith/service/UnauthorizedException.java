package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class UnauthorizedException extends ServiceException {
  public UnauthorizedException(String message) {
    super(message);
  }

  public UnauthorizedException(String message, Throwable cause) {
    super(message, cause);
  }
}
