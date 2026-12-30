package com.jordansimsmith.http;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.exc.InvalidDefinitionException;
import com.fasterxml.jackson.databind.exc.ValueInstantiationException;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jordansimsmith.service.BadRequestException;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
class HttpRequestReader<TRequest> {
  private static final Pattern PATH_PARAMETER = Pattern.compile("\\{([^{}]+)}");

  private final ObjectMapper objectMapper;
  private final ObjectReader reader;
  private final RecordComponent[] components;
  private final Set<String> pathFields;
  private final RequestBinding<TRequest> binding;

  public HttpRequestReader(
      ObjectMapper objectMapper, RequestBinding<TRequest> binding, String path) {
    this.objectMapper = objectMapper;
    this.binding = binding;
    var requestType = binding.requestType();
    if (!requestType.isRecord()) {
      throw new IllegalArgumentException("Request type must be a record");
    }
    components = Objects.requireNonNull(requestType.getRecordComponents());
    pathFields =
        PATH_PARAMETER
            .matcher(path)
            .results()
            .map(match -> Objects.requireNonNull(match.group(1)))
            .collect(Collectors.toUnmodifiableSet());
    var fieldNames = new HashSet<String>();
    for (var component : components) {
      var name = getFieldName(component);
      if (!fieldNames.add(name)) {
        throw new IllegalArgumentException("Duplicate request field: " + name);
      }
      var type = component.getType();
      if (name.equals(binding.bodyField())) {
        var bodyType = binding.isBinaryBody() ? byte[].class : String.class;
        if (type != bodyType || pathFields.contains(name)) {
          throw new IllegalArgumentException("Incompatible body field: " + name);
        }
      }
      if (pathFields.contains(name)
          && (type.isRecord()
              || List.class.isAssignableFrom(type)
              || Map.class.isAssignableFrom(type))) {
        throw new IllegalArgumentException("Path fields must be scalar: " + name);
      }
    }
    if (!fieldNames.containsAll(pathFields)) {
      throw new IllegalArgumentException(
          "Route parameters must exist in the request model: " + path);
    }
    if (binding.bodyField() != null && !fieldNames.contains(binding.bodyField())) {
      throw new IllegalArgumentException("Invalid body binding: " + binding.bodyField());
    }
    reader =
        objectMapper
            .readerFor(requestType)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .with(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
  }

  public TRequest read(APIGatewayProxyRequestEvent event) throws BadRequestException {
    var input = objectMapper.createObjectNode();
    var queryParameters = event.getQueryStringParameters();
    var multiValueQueryParameters = event.getMultiValueQueryStringParameters();
    for (var component : components) {
      var name = getFieldName(component);
      var list = List.class.isAssignableFrom(component.getType());
      if (list
          && multiValueQueryParameters != null
          && multiValueQueryParameters.containsKey(name)) {
        input.set(name, objectMapper.valueToTree(multiValueQueryParameters.get(name)));
      } else if (queryParameters != null && queryParameters.containsKey(name)) {
        var value = queryParameters.get(name);
        if (list) {
          input.set(name, objectMapper.createArrayNode().add(value));
        } else {
          input.put(name, value);
        }
      }
    }
    if (binding.bodyField() != null) {
      if (event.getBody() == null) {
        throw new BadRequestException("request body is required");
      }
      var bytes = readBodyBytes(event);
      input.set(
          binding.bodyField(),
          objectMapper.valueToTree(
              binding.isBinaryBody() ? bytes : new String(bytes, StandardCharsets.UTF_8)));
    } else if (event.getBody() != null) {
      input.setAll(readBody(event));
    }
    var pathParameters = event.getPathParameters();
    for (var name : pathFields) {
      var value = pathParameters == null ? null : pathParameters.get(name);
      if (value == null) {
        throw new BadRequestException(name + " is required");
      }
      try {
        input.put(name, URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8));
      } catch (IllegalArgumentException e) {
        throw new BadRequestException("invalid path parameter: " + name, e);
      }
    }
    var request = deserialize(input);
    validate(request, "");
    return request;
  }

  private byte[] readBodyBytes(APIGatewayProxyRequestEvent event) throws BadRequestException {
    var body = event.getBody();
    if (Boolean.TRUE.equals(event.getIsBase64Encoded())) {
      try {
        return Base64.getDecoder().decode(body);
      } catch (IllegalArgumentException e) {
        throw new BadRequestException("invalid request body", e);
      }
    }
    return body.getBytes(StandardCharsets.UTF_8);
  }

  private ObjectNode readBody(APIGatewayProxyRequestEvent event) throws BadRequestException {
    var bytes = readBodyBytes(event);
    try {
      var input = objectMapper.readTree(bytes);
      if (!(input instanceof ObjectNode object)) {
        throw new BadRequestException("invalid request body");
      }
      return object;
    } catch (IOException e) {
      throw new BadRequestException("invalid request body", e);
    }
  }

  private TRequest deserialize(ObjectNode input) throws BadRequestException {
    try {
      return reader.readValue(input);
    } catch (InvalidDefinitionException | ValueInstantiationException e) {
      throw new IllegalStateException("Failed to construct HTTP request model", e);
    } catch (JsonProcessingException e) {
      throw new BadRequestException("invalid request body or parameters", e);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read HTTP request model", e);
    }
  }

  private static String getFieldName(RecordComponent component) {
    try {
      var field = component.getDeclaringRecord().getDeclaredField(component.getName());
      var property = field.getAnnotation(JsonProperty.class);
      return property == null || property.value().isEmpty()
          ? component.getName()
          : property.value();
    } catch (NoSuchFieldException e) {
      throw new IllegalStateException("Missing record field", e);
    }
  }

  private static void validate(@Nullable Object object, String path) throws BadRequestException {
    if (object == null) {
      throw new BadRequestException(path + " is required");
    }
    if (object.getClass().isRecord()) {
      for (var component : Objects.requireNonNull(object.getClass().getRecordComponents())) {
        try {
          var field = object.getClass().getDeclaredField(component.getName());
          var accessor = component.getAccessor();
          accessor.setAccessible(true);
          var value = accessor.invoke(object);
          if (value == null && field.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
            continue;
          }
          var name = getFieldName(component);
          var fieldPath = path.isEmpty() ? name : path + "." + name;
          validate(value, fieldPath);
        } catch (ReflectiveOperationException e) {
          throw new IllegalStateException(
              "Failed to read request field: " + component.getName(), e);
        }
      }
    } else if (object instanceof List<?> values) {
      for (int index = 0; index < values.size(); index++) {
        validate(values.get(index), path + "[" + index + "]");
      }
    } else if (object instanceof Map<?, ?> values) {
      for (var entry : values.entrySet()) {
        var key = entry.getKey();
        var value = entry.getValue();
        validate(value, path + "[\"" + key + "\"]");
      }
    }
  }
}
