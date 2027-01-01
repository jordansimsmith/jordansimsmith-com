package com.jordansimsmith.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent.ProxyRequestContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
public class RequestContextFactoryTest {
  private final RequestContextFactory factory = new RequestContextFactory();

  @Test
  void createCtxShouldReadPrincipalFromRestProxyEvent() throws Exception {
    // arrange
    var event =
        new ObjectMapper()
            .readValue(
                """
                {
                  "requestContext": {
                    "authorizer": {"principalId": "alice"}
                  }
                }
                """,
                APIGatewayProxyRequestEvent.class);

    // act
    var ctx = factory.createCtx(event);

    // assert
    assertThat(ctx.user()).isEqualTo("alice");
  }

  @Test
  void createCtxShouldUseVerifiedPrincipalWhenAuthorizationHeadersDisagree() {
    // arrange
    var requestContext = new ProxyRequestContext();
    requestContext.setAuthorizer(Map.of("principalId", "alice"));
    var event =
        new APIGatewayProxyRequestEvent()
            .withRequestContext(requestContext)
            .withHeaders(
                Map.of(
                    "Authorization", "Basic Ym9iOndyb25n",
                    "authorization", "Basic Y2Fyb2w6d3Jvbmc="));

    // act
    var ctx = factory.createCtx(event);

    // assert
    assertThat(ctx.user()).isEqualTo("alice");
  }

  @Test
  void createCtxShouldFailWhenAuthorizerIdentityIsMissing() {
    // arrange
    var requestContext = new ProxyRequestContext();
    requestContext.setAuthorizer(Map.of());
    var events =
        List.of(
            new APIGatewayProxyRequestEvent(),
            new APIGatewayProxyRequestEvent().withRequestContext(new ProxyRequestContext()),
            new APIGatewayProxyRequestEvent().withRequestContext(requestContext));

    // act and assert
    for (var event : events) {
      event.withHeaders(Map.of("Authorization", "Basic YWxpY2U6cGFzc3dvcmQ="));
      assertThatThrownBy(() -> factory.createCtx(event)).isInstanceOf(NullPointerException.class);
    }
  }
}
