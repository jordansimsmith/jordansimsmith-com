terraform {
  backend "s3" {
    bucket = "jordansimsmith-terraform"
    key    = "platform/infra/terraform.tfstate"
    region = "ap-southeast-2"
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "= 6.75.0"
    }
  }

  required_version = ">= 1.9.0"
}

provider "aws" {
  region = "ap-southeast-2"
}

variable "artifacts" {
  type    = map(string)
  default = {}
}

locals {
  functions = [
    "football_calendar_api_update_fixtures",
    "event_calendar_api_update_events",
    "subfootball_tracker_api_update_page_content"
  ]

  dead_letter_queues = [
    "tcg_inventory_scan_identification_dlq.fifo",
    "tcg_inventory_reports_dlq.fifo",
    "tcg_inventory_pricing_dlq.fifo",
    "tcg_inventory_publish_dlq.fifo",
    "tcg_inventory_orders_dlq.fifo",
    "tcg_inventory_imports_dlq.fifo",
    "tcg_inventory_catalog_dlq.fifo",
    "auction_tracker_jobs_dlq.fifo",
    "price_tracker_jobs_dlq.fifo",
  ]

  subscriptions = ["jordansimsmith@gmail.com"]
}

data "aws_iam_policy_document" "api_gateway_cloudwatch_assume_role" {
  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRole"]

    principals {
      identifiers = ["apigateway.amazonaws.com"]
      type        = "Service"
    }
  }
}

resource "aws_iam_role" "api_gateway_cloudwatch" {
  name               = "api_gateway_cloudwatch"
  assume_role_policy = data.aws_iam_policy_document.api_gateway_cloudwatch_assume_role.json
}

resource "aws_iam_role_policy_attachment" "api_gateway_cloudwatch" {
  role       = aws_iam_role.api_gateway_cloudwatch.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonAPIGatewayPushToCloudWatchLogs"
}

resource "aws_api_gateway_account" "this" {
  cloudwatch_role_arn = aws_iam_role.api_gateway_cloudwatch.arn

  depends_on = [aws_iam_role_policy_attachment.api_gateway_cloudwatch]
}

resource "aws_sns_topic" "lambda_failure_notifications" {
  name = "lambda_failure_notifications"
}

data "aws_iam_policy_document" "lambda_failure_notifications_policy" {
  statement {
    effect = "Allow"

    principals {
      identifiers = ["cloudwatch.amazonaws.com"]
      type        = "Service"
    }

    actions   = ["SNS:Publish"]
    resources = [aws_sns_topic.lambda_failure_notifications.arn]
  }
}

resource "aws_sns_topic_policy" "lambda_failure_notifications" {
  arn    = aws_sns_topic.lambda_failure_notifications.arn
  policy = data.aws_iam_policy_document.lambda_failure_notifications_policy.json
}

resource "aws_sns_topic_subscription" "lambda_failure_email" {
  for_each = toset(local.subscriptions)

  topic_arn = aws_sns_topic.lambda_failure_notifications.arn
  protocol  = "email"
  endpoint  = each.value
}

resource "aws_cloudwatch_metric_alarm" "lambda_failures" {
  for_each = toset(local.functions)

  alarm_name          = "${each.value}_failure_alarm"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 1
  threshold           = 10
  alarm_description   = "This alarm monitors for >10% error rate in 24hrs for the ${each.value} lambda function"
  treat_missing_data  = "notBreaching"

  metric_query {
    id          = "errors"
    return_data = false

    metric {
      metric_name = "Errors"
      namespace   = "AWS/Lambda"
      period      = 86400
      stat        = "Sum"

      dimensions = {
        FunctionName = each.value
      }
    }
  }

  metric_query {
    id          = "invocations"
    return_data = false

    metric {
      metric_name = "Invocations"
      namespace   = "AWS/Lambda"
      period      = 86400
      stat        = "Sum"

      dimensions = {
        FunctionName = each.value
      }
    }
  }

  metric_query {
    id          = "error_rate"
    return_data = true
    expression  = "(errors / invocations) * 100"
  }

  alarm_actions = [aws_sns_topic.lambda_failure_notifications.arn]
  ok_actions    = [aws_sns_topic.lambda_failure_notifications.arn]
}

resource "aws_cloudwatch_metric_alarm" "dead_letter_queue" {
  for_each = toset(local.dead_letter_queues)

  alarm_name          = "${each.value}_alarm"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 1
  threshold           = 0
  alarm_description   = "This alarm fires when the ${each.value} DLQ has messages"
  treat_missing_data  = "notBreaching"

  metric_query {
    id          = "messages"
    return_data = true

    metric {
      metric_name = "ApproximateNumberOfMessagesVisible"
      namespace   = "AWS/SQS"
      period      = 60
      stat        = "Maximum"

      dimensions = {
        QueueName = each.value
      }
    }
  }

  alarm_actions = [aws_sns_topic.lambda_failure_notifications.arn]
  ok_actions    = [aws_sns_topic.lambda_failure_notifications.arn]
}
