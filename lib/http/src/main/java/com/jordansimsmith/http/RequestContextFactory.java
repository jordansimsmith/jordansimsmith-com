package com.jordansimsmith.http;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.jordansimsmith.service.RequestContext;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class RequestContextFactory {

  public RequestContext createCtx(APIGatewayProxyRequestEvent event) {
    var user =
        (String)
            Objects.requireNonNull(
                event.getRequestContext().getAuthorizer().get("principalId"),
                "Missing authorizer principalId");
    return new RequestContext(user);
  }
}
