data "aws_region" "current" {}

data "aws_caller_identity" "current" {}

locals {
  cors_enabled = var.cors_origin != null

  cors_allow_headers = "Authorization,Content-Type"
  cors_allow_methods = "GET,POST,PUT,PATCH,DELETE,OPTIONS"

  api_lambdas = toset([for endpoint in var.endpoints : endpoint.lambda])

  # the shared authorizer is owned by the auth_api service and referenced
  # by convention through its stable live alias
  authorizer_uri = "arn:aws:apigateway:${data.aws_region.current.region}:lambda:path/2015-03-31/functions/arn:aws:lambda:${data.aws_region.current.region}:${data.aws_caller_identity.current.account_id}:function:auth_api_auth:live/invocations"

  resource_paths = toset(flatten([
    for endpoint in var.endpoints : [
      for depth in range(length(split("/", endpoint.path))) :
      join("/", slice(split("/", endpoint.path), 0, depth + 1))
    ]
  ]))

  root_resources = toset([for path in local.resource_paths : path if length(split("/", path)) == 1])

  child_resources = {
    for path in local.resource_paths : path => {
      path_part = element(split("/", path), 1)
      parent    = element(split("/", path), 0)
    } if length(split("/", path)) == 2
  }

  depth_3_resources = {
    for path in local.resource_paths : path => {
      path_part = element(split("/", path), 2)
      parent    = join("/", slice(split("/", path), 0, 2))
    } if length(split("/", path)) == 3
  }

  depth_4_resources = {
    for path in local.resource_paths : path => {
      path_part = element(split("/", path), 3)
      parent    = join("/", slice(split("/", path), 0, 3))
    } if length(split("/", path)) == 4
  }

  depth_5_resources = {
    for path in local.resource_paths : path => {
      path_part = element(split("/", path), 4)
      parent    = join("/", slice(split("/", path), 0, 4))
    } if length(split("/", path)) == 5
  }

  depth_6_resources = {
    for path in local.resource_paths : path => {
      path_part = element(split("/", path), 5)
      parent    = join("/", slice(split("/", path), 0, 5))
    } if length(split("/", path)) == 6
  }

  resource_ids = merge(
    { for path, resource in aws_api_gateway_resource.root_resource : path => resource.id },
    { for path, resource in aws_api_gateway_resource.child_resource : path => resource.id },
    { for path, resource in aws_api_gateway_resource.depth_3_resource : path => resource.id },
    { for path, resource in aws_api_gateway_resource.depth_4_resource : path => resource.id },
    { for path, resource in aws_api_gateway_resource.depth_5_resource : path => resource.id },
    { for path, resource in aws_api_gateway_resource.depth_6_resource : path => resource.id },
  )

  options_resources = local.cors_enabled ? local.resource_paths : toset([])
}

resource "aws_api_gateway_rest_api" "this" {
  name               = "${var.application_id}_gateway"
  binary_media_types = var.binary_media_types
}

resource "aws_cloudwatch_log_group" "access" {
  name              = "/aws/apigateway/${var.application_id}/access"
  retention_in_days = 30
}

resource "aws_cloudwatch_log_group" "execution" {
  name              = "API-Gateway-Execution-Logs_${aws_api_gateway_rest_api.this.id}/prod"
  retention_in_days = 30
}

resource "aws_api_gateway_resource" "root_resource" {
  for_each = local.root_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_rest_api.this.root_resource_id
  path_part   = each.value
}

resource "aws_api_gateway_resource" "child_resource" {
  for_each = local.child_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_resource.root_resource[each.value.parent].id
  path_part   = each.value.path_part
}

resource "aws_api_gateway_resource" "depth_3_resource" {
  for_each = local.depth_3_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_resource.child_resource[each.value.parent].id
  path_part   = each.value.path_part
}

resource "aws_api_gateway_resource" "depth_4_resource" {
  for_each = local.depth_4_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_resource.depth_3_resource[each.value.parent].id
  path_part   = each.value.path_part
}

resource "aws_api_gateway_resource" "depth_5_resource" {
  for_each = local.depth_5_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_resource.depth_4_resource[each.value.parent].id
  path_part   = each.value.path_part
}

resource "aws_api_gateway_resource" "depth_6_resource" {
  for_each = local.depth_6_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  parent_id   = aws_api_gateway_resource.depth_5_resource[each.value.parent].id
  path_part   = each.value.path_part
}

resource "aws_api_gateway_authorizer" "this" {
  count = var.authorization == "CUSTOM" ? 1 : 0

  name                             = "${var.application_id}_authorizer"
  rest_api_id                      = aws_api_gateway_rest_api.this.id
  authorizer_uri                   = local.authorizer_uri
  type                             = "REQUEST"
  identity_source                  = "method.request.header.Authorization"
  authorizer_result_ttl_in_seconds = 300
}

resource "aws_api_gateway_method" "method" {
  for_each = var.endpoints

  rest_api_id   = aws_api_gateway_rest_api.this.id
  resource_id   = local.resource_ids[each.value.path]
  http_method   = each.value.method
  authorization = var.authorization
  authorizer_id = var.authorization == "CUSTOM" ? aws_api_gateway_authorizer.this[0].id : null
}

resource "aws_api_gateway_integration" "integration" {
  for_each = var.endpoints

  rest_api_id             = aws_api_gateway_rest_api.this.id
  resource_id             = local.resource_ids[each.value.path]
  http_method             = aws_api_gateway_method.method[each.key].http_method
  integration_http_method = "POST"
  type                    = "AWS_PROXY"
  uri                     = module.lambda.lambda_functions[each.value.lambda].qualified_invoke_arn
}

resource "aws_api_gateway_gateway_response" "unauthorized" {
  count = var.authorization == "CUSTOM" ? 1 : 0

  rest_api_id   = aws_api_gateway_rest_api.this.id
  status_code   = "401"
  response_type = "UNAUTHORIZED"

  response_templates = {
    "application/json" = "{\"message\":$context.error.messageString}"
  }

  response_parameters = merge(
    {
      "gatewayresponse.header.WWW-Authenticate" = "'Basic'"
    },
    local.cors_enabled ? {
      "gatewayresponse.header.Access-Control-Allow-Origin"  = "'${var.cors_origin}'"
      "gatewayresponse.header.Access-Control-Allow-Headers" = "'${local.cors_allow_headers}'"
      "gatewayresponse.header.Access-Control-Allow-Methods" = "'${local.cors_allow_methods}'"
    } : {},
  )
}

resource "aws_api_gateway_gateway_response" "default_4xx" {
  count = local.cors_enabled ? 1 : 0

  rest_api_id   = aws_api_gateway_rest_api.this.id
  response_type = "DEFAULT_4XX"

  response_templates = {
    "application/json" = "{\"message\":$context.error.messageString}"
  }

  response_parameters = {
    "gatewayresponse.header.Access-Control-Allow-Origin"  = "'${var.cors_origin}'"
    "gatewayresponse.header.Access-Control-Allow-Headers" = "'${local.cors_allow_headers}'"
    "gatewayresponse.header.Access-Control-Allow-Methods" = "'${local.cors_allow_methods}'"
  }
}

resource "aws_api_gateway_gateway_response" "default_5xx" {
  count = local.cors_enabled ? 1 : 0

  rest_api_id   = aws_api_gateway_rest_api.this.id
  response_type = "DEFAULT_5XX"

  response_templates = {
    "application/json" = "{\"message\":$context.error.messageString}"
  }

  response_parameters = {
    "gatewayresponse.header.Access-Control-Allow-Origin"  = "'${var.cors_origin}'"
    "gatewayresponse.header.Access-Control-Allow-Headers" = "'${local.cors_allow_headers}'"
    "gatewayresponse.header.Access-Control-Allow-Methods" = "'${local.cors_allow_methods}'"
  }
}

resource "aws_api_gateway_method" "options" {
  for_each = local.options_resources

  rest_api_id   = aws_api_gateway_rest_api.this.id
  resource_id   = local.resource_ids[each.key]
  http_method   = "OPTIONS"
  authorization = "NONE"
}

resource "aws_api_gateway_integration" "options" {
  for_each = local.options_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  resource_id = local.resource_ids[each.key]
  http_method = aws_api_gateway_method.options[each.key].http_method
  type        = "MOCK"

  request_templates = {
    "application/json" = "{\"statusCode\": 200}"
  }
}

resource "aws_api_gateway_method_response" "options" {
  for_each = local.options_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  resource_id = local.resource_ids[each.key]
  http_method = aws_api_gateway_method.options[each.key].http_method
  status_code = "200"

  response_parameters = {
    "method.response.header.Access-Control-Allow-Headers" = true
    "method.response.header.Access-Control-Allow-Methods" = true
    "method.response.header.Access-Control-Allow-Origin"  = true
  }

  response_models = {
    "application/json" = "Empty"
  }
}

resource "aws_api_gateway_integration_response" "options" {
  for_each = local.options_resources

  rest_api_id = aws_api_gateway_rest_api.this.id
  resource_id = local.resource_ids[each.key]
  http_method = aws_api_gateway_method.options[each.key].http_method
  status_code = aws_api_gateway_method_response.options[each.key].status_code

  response_parameters = {
    "method.response.header.Access-Control-Allow-Headers" = "'${local.cors_allow_headers}'"
    "method.response.header.Access-Control-Allow-Methods" = "'${local.cors_allow_methods}'"
    "method.response.header.Access-Control-Allow-Origin"  = "'${var.cors_origin}'"
  }
}

resource "aws_api_gateway_deployment" "this" {
  rest_api_id = aws_api_gateway_rest_api.this.id

  triggers = {
    redeployment = sha1(jsonencode([
      aws_api_gateway_authorizer.this,
      aws_api_gateway_gateway_response.unauthorized,
      aws_api_gateway_gateway_response.default_4xx,
      aws_api_gateway_gateway_response.default_5xx,
      aws_api_gateway_resource.root_resource,
      aws_api_gateway_resource.child_resource,
      aws_api_gateway_resource.depth_3_resource,
      aws_api_gateway_resource.depth_4_resource,
      aws_api_gateway_resource.depth_5_resource,
      aws_api_gateway_resource.depth_6_resource,
      aws_api_gateway_method.method,
      aws_api_gateway_integration.integration,
      aws_api_gateway_method.options,
      aws_api_gateway_integration.options,
      aws_api_gateway_method_response.options,
      aws_api_gateway_integration_response.options,
      var.binary_media_types,
    ]))
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_api_gateway_stage" "prod" {
  deployment_id        = aws_api_gateway_deployment.this.id
  rest_api_id          = aws_api_gateway_rest_api.this.id
  stage_name           = "prod"
  xray_tracing_enabled = true

  access_log_settings {
    destination_arn = aws_cloudwatch_log_group.access.arn
    format = jsonencode({
      extended_request_id = "$context.extendedRequestId"
      http_method         = "$context.httpMethod"
      protocol            = "$context.protocol"
      request_id          = "$context.requestId"
      request_time        = "$context.requestTime"
      resource_path       = "$context.resourcePath"
      response_length     = "$context.responseLength"
      source_ip           = "$context.identity.sourceIp"
      status              = "$context.status"
    })
  }

  depends_on = [aws_cloudwatch_log_group.execution]
}

resource "aws_api_gateway_method_settings" "all" {
  rest_api_id = aws_api_gateway_rest_api.this.id
  stage_name  = aws_api_gateway_stage.prod.stage_name
  method_path = "*/*"

  settings {
    data_trace_enabled = false
    logging_level      = "INFO"
  }
}
