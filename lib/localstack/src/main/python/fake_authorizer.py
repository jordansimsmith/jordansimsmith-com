import base64

from localstack.services.apigateway.next_gen.execute_api.handlers import (
    preprocess_request,
)


def authorize_request(chain, context, response):
    authorization = context.invocation_request["headers"]["Authorization"]
    credentials = base64.b64decode(authorization.removeprefix("Basic ")).decode()
    user = credentials.split(":", 1)[0]
    context.context_variables["authorizer"] = {"principalId": user}


# localstack community skips lambda authorizers; supply their context in workflow tests.
preprocess_request.append(authorize_request)
