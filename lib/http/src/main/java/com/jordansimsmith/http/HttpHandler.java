package com.jordansimsmith.http;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jordansimsmith.service.RequestContext;
import com.jordansimsmith.service.ServiceException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HttpHandler
    implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayV2HTTPResponse> {
  private static final Logger LOGGER = LoggerFactory.getLogger(HttpHandler.class);

  private final RequestContextFactory requestContextFactory;
  private final HttpResponseFactory httpResponseFactory;
  private final Map<Route, Endpoint> endpoints;

  private HttpHandler(
      RequestContextFactory requestContextFactory,
      HttpResponseFactory httpResponseFactory,
      Map<Route, Endpoint> endpoints) {
    this.requestContextFactory = requestContextFactory;
    this.httpResponseFactory = httpResponseFactory;
    this.endpoints = Map.copyOf(endpoints);
  }

  public static Builder builder(
      ObjectMapper objectMapper,
      RequestContextFactory requestContextFactory,
      HttpResponseFactory httpResponseFactory) {
    return new Builder(objectMapper, requestContextFactory, httpResponseFactory);
  }

  @Override
  public APIGatewayV2HTTPResponse handleRequest(
      APIGatewayProxyRequestEvent event, Context context) {
    try {
      return doHandleRequest(event);
    } catch (ServiceException e) {
      return httpResponseFactory.serviceError(e);
    } catch (RuntimeException e) {
      LOGGER.error("error processing HTTP request", e);
      throw e;
    }
  }

  private APIGatewayV2HTTPResponse doHandleRequest(APIGatewayProxyRequestEvent event)
      throws ServiceException {
    var route = new Route(event.getHttpMethod(), event.getResource());
    var endpoint = endpoints.get(route);
    if (endpoint == null) {
      throw new IllegalStateException(
          "No registered endpoint for " + route.method() + " " + route.path());
    }
    return endpoint.handle(requestContextFactory.createFromHeaders(event.getHeaders()), event);
  }

  @FunctionalInterface
  public interface Operation<TRequest, TResponse> {
    TResponse invoke(RequestContext ctx, TRequest request) throws ServiceException;
  }

  @FunctionalInterface
  private interface Endpoint {
    APIGatewayV2HTTPResponse handle(RequestContext ctx, APIGatewayProxyRequestEvent event)
        throws ServiceException;
  }

  private record Route(String method, String path) {}

  public static class Builder {
    private final ObjectMapper objectMapper;
    private final RequestContextFactory requestContextFactory;
    private final HttpResponseFactory httpResponseFactory;
    private final Map<Route, Endpoint> endpoints = new HashMap<>();

    private Builder(
        ObjectMapper objectMapper,
        RequestContextFactory requestContextFactory,
        HttpResponseFactory httpResponseFactory) {
      this.objectMapper = Objects.requireNonNull(objectMapper);
      this.requestContextFactory = Objects.requireNonNull(requestContextFactory);
      this.httpResponseFactory = Objects.requireNonNull(httpResponseFactory);
    }

    public <TRequest, TResponse> Builder get(
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("GET", path, binding, operation, successStatus);
    }

    public <TRequest, TResponse> Builder get(
        String path,
        Class<TRequest> requestType,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("GET", path, RequestBinding.forType(requestType), operation, successStatus);
    }

    public <TRequest, TResponse> Builder post(
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("POST", path, binding, operation, successStatus);
    }

    public <TRequest, TResponse> Builder post(
        String path,
        Class<TRequest> requestType,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("POST", path, RequestBinding.forType(requestType), operation, successStatus);
    }

    public <TRequest, TResponse> Builder put(
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("PUT", path, binding, operation, successStatus);
    }

    public <TRequest, TResponse> Builder put(
        String path,
        Class<TRequest> requestType,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("PUT", path, RequestBinding.forType(requestType), operation, successStatus);
    }

    public <TRequest, TResponse> Builder patch(
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("PATCH", path, binding, operation, successStatus);
    }

    public <TRequest, TResponse> Builder patch(
        String path,
        Class<TRequest> requestType,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("PATCH", path, RequestBinding.forType(requestType), operation, successStatus);
    }

    public <TRequest, TResponse> Builder delete(
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register("DELETE", path, binding, operation, successStatus);
    }

    public <TRequest, TResponse> Builder delete(
        String path,
        Class<TRequest> requestType,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      return register(
          "DELETE", path, RequestBinding.forType(requestType), operation, successStatus);
    }

    public HttpHandler build() {
      if (endpoints.isEmpty()) {
        throw new IllegalStateException("At least one endpoint must be registered");
      }
      return new HttpHandler(requestContextFactory, httpResponseFactory, endpoints);
    }

    private <TRequest, TResponse> Builder register(
        String method,
        String path,
        RequestBinding<TRequest> binding,
        Operation<TRequest, TResponse> operation,
        int successStatus) {
      Objects.requireNonNull(operation);
      if (successStatus < 200
          || successStatus >= 300
          || successStatus == 204
          || successStatus == 205) {
        throw new IllegalArgumentException(
            "Success status must allow a JSON body: " + successStatus);
      }
      var route = new Route(method, path);
      if (endpoints.containsKey(route)) {
        throw new IllegalArgumentException("Duplicate endpoint: " + method + " " + path);
      }
      var reader = new HttpRequestReader<>(objectMapper, binding, path);
      endpoints.put(
          route,
          (ctx, event) -> {
            var request = reader.read(event);
            var response =
                Objects.requireNonNull(operation.invoke(ctx, request), "Service response");
            return httpResponseFactory.create(successStatus, response);
          });
      return this;
    }
  }
}
