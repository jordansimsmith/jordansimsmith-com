package com.jordansimsmith.http;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.BadRequestException;
import com.jordansimsmith.service.ConflictException;
import com.jordansimsmith.service.ForbiddenException;
import com.jordansimsmith.service.NotFoundException;
import com.jordansimsmith.service.ServiceException;
import com.jordansimsmith.service.ServiceUnavailableException;
import com.jordansimsmith.service.UnauthorizedException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class HttpResponseFactory {
  private final ObjectMapper objectMapper;
  private final Map<String, String> headers;

  private HttpResponseFactory(ObjectMapper objectMapper, Map<String, String> headers) {
    this.objectMapper = objectMapper;
    this.headers = headers;
  }

  public APIGatewayV2HTTPResponse ok(Object body) {
    return buildResponse(200, body);
  }

  public APIGatewayV2HTTPResponse create(int statusCode, Object body) {
    return buildResponse(statusCode, body);
  }

  public APIGatewayV2HTTPResponse created(Object body) {
    return buildResponse(201, body);
  }

  public APIGatewayV2HTTPResponse accepted() {
    return APIGatewayV2HTTPResponse.builder().withStatusCode(202).withHeaders(headers).build();
  }

  public APIGatewayV2HTTPResponse accepted(Object body) {
    return buildResponse(202, body);
  }

  public APIGatewayV2HTTPResponse noContent() {
    return APIGatewayV2HTTPResponse.builder().withStatusCode(204).withHeaders(headers).build();
  }

  public APIGatewayV2HTTPResponse badRequest(Object body) {
    return buildResponse(400, body);
  }

  public APIGatewayV2HTTPResponse notFound(Object body) {
    return buildResponse(404, body);
  }

  public APIGatewayV2HTTPResponse conflict(Object body) {
    return buildResponse(409, body);
  }

  public APIGatewayV2HTTPResponse serviceUnavailable(Object body) {
    return buildResponse(503, body);
  }

  public APIGatewayV2HTTPResponse serviceError(ServiceException exception) {
    int statusCode =
        switch (exception) {
          case BadRequestException ignored -> 400;
          case UnauthorizedException ignored -> 401;
          case ForbiddenException ignored -> 403;
          case NotFoundException ignored -> 404;
          case ConflictException ignored -> 409;
          case ServiceUnavailableException ignored -> 503;
        };

    return buildResponse(
        statusCode, Map.of("message", Objects.requireNonNull(exception.getMessage())));
  }

  private APIGatewayV2HTTPResponse buildResponse(int statusCode, Object body) {
    try {
      return APIGatewayV2HTTPResponse.builder()
          .withStatusCode(statusCode)
          .withHeaders(headers)
          .withBody(objectMapper.writeValueAsString(body))
          .build();
    } catch (Exception e) {
      throw new RuntimeException("Failed to serialize response body", e);
    }
  }

  public static class Builder {
    private final ObjectMapper objectMapper;
    @Nullable private String allowedOrigin;

    public Builder(ObjectMapper objectMapper) {
      this.objectMapper = objectMapper;
    }

    public Builder withAllowedOrigin(String url) {
      this.allowedOrigin = url;
      return this;
    }

    public HttpResponseFactory build() {
      var headers = new HashMap<String, String>();
      headers.put("Content-Type", "application/json; charset=utf-8");
      if (allowedOrigin != null) {
        headers.put("Access-Control-Allow-Origin", allowedOrigin);
      }
      return new HttpResponseFactory(objectMapper, headers);
    }
  }
}
