package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BadRequestException extends ServiceException {
  public BadRequestException(String message) {
    super(message);
  }

  public BadRequestException(String message, Throwable cause) {
    super(message, cause);
  }
}
