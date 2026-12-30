package com.jordansimsmith.http;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class RequestBinding<TRequest> {
  private final Class<TRequest> requestType;
  @Nullable private final String bodyField;
  private final boolean binaryBody;

  private RequestBinding(
      Class<TRequest> requestType, @Nullable String bodyField, boolean binaryBody) {
    this.requestType = requestType;
    this.bodyField = bodyField;
    this.binaryBody = binaryBody;
  }

  public static <TRequest> RequestBinding<TRequest> forType(Class<TRequest> requestType) {
    return new RequestBinding<>(requestType, null, false);
  }

  public RequestBinding<TRequest> textBody(String field) {
    return new RequestBinding<>(requestType, field, false);
  }

  public RequestBinding<TRequest> binaryBody(String field) {
    return new RequestBinding<>(requestType, field, true);
  }

  public Class<TRequest> requestType() {
    return requestType;
  }

  @Nullable
  public String bodyField() {
    return bodyField;
  }

  public boolean isBinaryBody() {
    return binaryBody;
  }
}
