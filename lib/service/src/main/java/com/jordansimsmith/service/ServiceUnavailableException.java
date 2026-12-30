package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ServiceUnavailableException extends ServiceException {
  public ServiceUnavailableException(String message) {
    super(message);
  }

  public ServiceUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
