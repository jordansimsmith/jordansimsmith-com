package com.jordansimsmith.service;

import org.jspecify.annotations.NullMarked;

@NullMarked
public abstract sealed class ServiceException extends Exception
    permits BadRequestException,
        UnauthorizedException,
        ForbiddenException,
        NotFoundException,
        ConflictException,
        ServiceUnavailableException {
  public ServiceException(String message) {
    super(message);
  }

  public ServiceException(String message, Throwable cause) {
    super(message, cause);
  }
}
