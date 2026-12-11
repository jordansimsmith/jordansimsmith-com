terraform {
  backend "s3" {
    bucket = "jordansimsmith-terraform"
    key    = "tcg_inventory_api/infra/terraform.tfstate"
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

  default_tags {
    tags = {
      application_id = local.application_id
    }
  }
}

provider "aws" {
  alias  = "us_east_1"
  region = "us-east-1"

  default_tags {
    tags = {
      application_id = local.application_id
    }
  }
}

variable "artifacts" {
  type = map(string)
}

variable "images" {
  type = map(object({
    repository = string
    uri        = string
  }))
}

locals {
  application_id = "tcg_inventory_api"

  queues = {
    reports = {
      name                        = "tcg_inventory_reports"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    pricing = {
      name                        = "tcg_inventory_pricing"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    publish = {
      name                        = "tcg_inventory_publish"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    orders = {
      name                        = "tcg_inventory_orders"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    imports = {
      name                        = "tcg_inventory_imports"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    scans = {
      name                        = "tcg_inventory_scans"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    scan_identification = {
      name                        = "tcg_inventory_scan_identification"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 960
    }
    catalog = {
      name                        = "tcg_inventory_catalog"
      fifo                        = true
      dlq                         = true
      content_based_deduplication = false
      max_receive_count           = 5
      visibility_timeout_seconds  = 3600
    }
  }

  queue_workers = {
    reports             = module.java_api.lambda_functions["reports_worker"]
    pricing             = module.java_api.lambda_functions["pricing_worker"]
    publish             = module.java_api.lambda_functions["publish_worker"]
    orders              = module.java_api.lambda_functions["orders_worker"]
    imports             = module.java_api.lambda_functions["imports_worker"]
    scans               = module.java_api.lambda_functions["scans_worker"]
    scan_identification = module.scan_worker.lambda_function
    catalog             = module.java_api.lambda_functions["catalog_worker"]
  }
}

module "java_api" {
  source = "../../infra/modules/java_api"

  application_id     = local.application_id
  domain_name        = "api.tcg-inventory.jordansimsmith.com"
  cors_origin        = "https://tcg-inventory.jordansimsmith.com"
  binary_media_types = ["image/jpeg"]

  lambdas = {
    api = {
      handler  = "com.jordansimsmith.tcginventory.TcgInventoryApiHandler"
      artifact = var.artifacts["api"]
    }
    reports_worker = {
      handler  = "com.jordansimsmith.tcginventory.reports.worker.ReportWorkerHandler"
      artifact = var.artifacts["report_worker"]
      timeout  = 900
    }
    pricing_worker = {
      handler  = "com.jordansimsmith.tcginventory.pricing.worker.PricingWorkerHandler"
      artifact = var.artifacts["pricing_worker"]
      timeout  = 900
    }
    publish_worker = {
      handler  = "com.jordansimsmith.tcginventory.publish.worker.PublishWorkerHandler"
      artifact = var.artifacts["publish_worker"]
      timeout  = 900
    }
    orders_worker = {
      handler  = "com.jordansimsmith.tcginventory.orders.worker.OrdersWorkerHandler"
      artifact = var.artifacts["orders_worker"]
      timeout  = 900
    }
    scans_worker = {
      handler  = "com.jordansimsmith.tcginventory.scans.worker.ScanWorkerHandler"
      artifact = var.artifacts["scans_worker"]
      timeout  = 900
    }
    imports_worker = {
      handler  = "com.jordansimsmith.tcginventory.imports.worker.ImportsWorkerHandler"
      artifact = var.artifacts["imports_worker"]
      timeout  = 900
    }
    catalog_worker = {
      handler  = "com.jordansimsmith.tcginventory.catalog.worker.CatalogWorkerHandler"
      artifact = var.artifacts["catalog_worker"]
      timeout  = 600
    }
  }

  endpoints = {
    get_catalog_card            = { path = "catalog/cards/{external_id}", method = "GET", lambda = "api" }
    find_catalog_alternatives   = { path = "catalog/cards/{external_id}/alternatives", method = "GET", lambda = "api" }
    find_catalog_cards          = { path = "catalog/cards", method = "GET", lambda = "api" }
    find_card_images            = { path = "catalog/cardimages", method = "GET", lambda = "api" }
    find_photos                 = { path = "photos", method = "GET", lambda = "api" }
    get_games                   = { path = "games", method = "GET", lambda = "api" }
    get_fetchtcg_account        = { path = "fetchtcg/account", method = "GET", lambda = "api" }
    update_fetchtcg_credentials = { path = "fetchtcg/credentials", method = "PUT", lambda = "api" }
    get_order_settings          = { path = "orders/settings", method = "GET", lambda = "api" }
    update_order_settings       = { path = "orders/settings", method = "PATCH", lambda = "api" }
    get_pricing                 = { path = "pricing", method = "GET", lambda = "api" }
    update_pricing              = { path = "pricing", method = "PATCH", lambda = "api" }
    create_reprice              = { path = "pricing/reprice", method = "POST", lambda = "api" }
    get_reprice                 = { path = "pricing/reprice", method = "GET", lambda = "api" }
    create_import               = { path = "imports", method = "POST", lambda = "api" }
    find_imports                = { path = "imports", method = "GET", lambda = "api" }
    get_import                  = { path = "imports/{import_id}", method = "GET", lambda = "api" }
    delete_import               = { path = "imports/{import_id}", method = "DELETE", lambda = "api" }
    create_sift                 = { path = "sifts", method = "POST", lambda = "api" }
    find_sifts                  = { path = "sifts", method = "GET", lambda = "api" }
    get_sift                    = { path = "sifts/{sift_id}", method = "GET", lambda = "api" }
    confirm_import              = { path = "imports/{import_id}/confirm", method = "POST", lambda = "api" }
    create_scan                 = { path = "scans", method = "POST", lambda = "api" }
    find_scans                  = { path = "scans", method = "GET", lambda = "api" }
    get_scan                    = { path = "scans/{scan_id}", method = "GET", lambda = "api" }
    identify_scan               = { path = "scans/{scan_id}/identify", method = "POST", lambda = "api" }
    confirm_scan                = { path = "scans/{scan_id}/confirm", method = "POST", lambda = "api" }
    delete_scan_row             = { path = "scans/{scan_id}/rows/{scan_position}", method = "DELETE", lambda = "api" }
    delete_scan                 = { path = "scans/{scan_id}", method = "DELETE", lambda = "api" }
    update_import_row           = { path = "imports/{import_id}/rows/{position}", method = "PUT", lambda = "api" }
    delete_import_row           = { path = "imports/{import_id}/rows/{position}", method = "DELETE", lambda = "api" }
    create_import_row_photo     = { path = "imports/{import_id}/rows/{position}/photos", method = "POST", lambda = "api" }
    delete_import_row_photo     = { path = "imports/{import_id}/rows/{position}/photos/{photo_id}", method = "DELETE", lambda = "api" }
    create_publish              = { path = "publish", method = "POST", lambda = "api" }
    get_publish                 = { path = "publish", method = "GET", lambda = "api" }
    create_report               = { path = "reports", method = "POST", lambda = "api" }
    get_reports                 = { path = "reports", method = "GET", lambda = "api" }
    find_skus                   = { path = "skus", method = "GET", lambda = "api" }
    get_sku                     = { path = "skus/{sku_id}", method = "GET", lambda = "api" }
    find_units                  = { path = "skus/{sku_id}/units", method = "GET", lambda = "api" }
    remove_unit                 = { path = "skus/{sku_id}/units/{sequence_number}", method = "DELETE", lambda = "api" }
    update_unit                 = { path = "skus/{sku_id}/units/{sequence_number}", method = "PUT", lambda = "api" }
    find_orders                 = { path = "orders", method = "GET", lambda = "api" }
    get_order                   = { path = "orders/{order_id}", method = "GET", lambda = "api" }
    confirm_order               = { path = "orders/{order_id}/confirm", method = "POST", lambda = "api" }
  }

  role_policy_arns = {
    dynamodb       = aws_iam_policy.lambda_dynamodb.arn
    sqs            = aws_iam_policy.lambda_sqs.arn
    secretsmanager = aws_iam_policy.lambda_secretsmanager.arn
    s3             = aws_iam_policy.lambda_s3.arn
  }

  providers = {
    aws.us_east_1 = aws.us_east_1
  }

  depends_on = [
    aws_dynamodb_table.tcg_inventory,
    aws_s3_bucket.tcg_inventory,
  ]
}

resource "aws_lambda_function_recursion_config" "worker" {
  for_each = local.queue_workers

  function_name  = each.value.function_name
  recursive_loop = "Allow"
}

module "sqs_queue" {
  for_each = local.queues

  source = "../../infra/modules/sqs_queue"

  name                        = each.value.name
  visibility_timeout_seconds  = each.value.visibility_timeout_seconds
  fifo                        = each.value.fifo
  dlq                         = each.value.dlq
  content_based_deduplication = each.value.content_based_deduplication
  max_receive_count           = each.value.max_receive_count
  lambda_trigger = {
    function_arn                       = local.queue_workers[each.key].qualified_arn
    batch_size                         = 1
    maximum_batching_window_in_seconds = 0
  }
}

resource "aws_s3_bucket" "tcg_inventory" {
  bucket = "api.tcg-inventory.jordansimsmith.com"
}

resource "aws_s3_bucket_cors_configuration" "tcg_inventory" {
  bucket = aws_s3_bucket.tcg_inventory.id

  cors_rule {
    allowed_headers = ["Content-Type", "If-None-Match"]
    allowed_methods = ["GET", "PUT"]
    allowed_origins = ["https://tcg-inventory.jordansimsmith.com"]
    max_age_seconds = 3000
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "tcg_inventory" {
  bucket = aws_s3_bucket.tcg_inventory.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "tcg_inventory" {
  bucket = aws_s3_bucket.tcg_inventory.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_dynamodb_table" "tcg_inventory" {
  name         = "tcg_inventory"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "pk"
  range_key    = "sk"

  attribute {
    name = "pk"
    type = "S"
  }

  attribute {
    name = "sk"
    type = "S"
  }

  attribute {
    name = "gsi1pk"
    type = "S"
  }

  attribute {
    name = "gsi1sk"
    type = "S"
  }

  attribute {
    name = "gsi2pk"
    type = "S"
  }

  attribute {
    name = "gsi2sk"
    type = "S"
  }

  attribute {
    name = "gsi3pk"
    type = "S"
  }

  attribute {
    name = "sequence_number"
    type = "N"
  }

  global_secondary_index {
    name            = "gsi1"
    hash_key        = "gsi1pk"
    range_key       = "gsi1sk"
    projection_type = "ALL"
  }

  global_secondary_index {
    name            = "gsi2"
    hash_key        = "gsi2pk"
    range_key       = "gsi2sk"
    projection_type = "ALL"
  }

  global_secondary_index {
    name            = "gsi3"
    hash_key        = "gsi3pk"
    range_key       = "sequence_number"
    projection_type = "ALL"
  }

  point_in_time_recovery {
    enabled = true
  }

  deletion_protection_enabled = true
}

data "aws_iam_policy_document" "scan_worker_ecr" {
  statement {
    effect = "Allow"

    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }

    actions = [
      "ecr:BatchGetImage",
      "ecr:GetDownloadUrlForLayer",
    ]
  }
}

resource "aws_ecr_repository_policy" "scan_worker" {
  repository = var.images["scan_worker"].repository
  policy     = data.aws_iam_policy_document.scan_worker_ecr.json
}

resource "aws_secretsmanager_secret" "tcg_inventory" {
  name                    = "tcg_inventory"
  recovery_window_in_days = 0
}

data "aws_iam_policy_document" "lambda_dynamodb" {
  statement {
    effect = "Allow"

    resources = [
      aws_dynamodb_table.tcg_inventory.arn,
      "${aws_dynamodb_table.tcg_inventory.arn}/index/*"
    ]

    actions = [
      "dynamodb:PutItem",
      "dynamodb:UpdateItem",
      "dynamodb:BatchWriteItem",
      "dynamodb:GetItem",
      "dynamodb:BatchGetItem",
      "dynamodb:Scan",
      "dynamodb:Query",
      "dynamodb:DeleteItem",
      "dynamodb:ConditionCheckItem",
      "dynamodb:TransactWriteItems",
    ]
  }

  statement {
    effect    = "Allow"
    resources = ["*"]
    actions   = ["dynamodb:ListTables"]
  }
}

resource "aws_iam_policy" "lambda_dynamodb" {
  name   = "${local.application_id}_lambda_dynamodb"
  policy = data.aws_iam_policy_document.lambda_dynamodb.json
}

data "aws_iam_policy_document" "lambda_sqs" {
  statement {
    effect = "Allow"

    resources = [
      module.sqs_queue["reports"].queue_arn,
      module.sqs_queue["pricing"].queue_arn,
      module.sqs_queue["publish"].queue_arn,
      module.sqs_queue["orders"].queue_arn,
      module.sqs_queue["imports"].queue_arn,
      module.sqs_queue["scans"].queue_arn,
    ]

    actions = [
      "sqs:SendMessage",
      "sqs:ReceiveMessage",
      "sqs:DeleteMessage",
      "sqs:GetQueueUrl",
      "sqs:GetQueueAttributes",
    ]
  }

  statement {
    effect = "Allow"

    resources = [
      module.sqs_queue["scan_identification"].queue_arn,
    ]

    actions = [
      "sqs:SendMessage",
      "sqs:GetQueueUrl",
    ]
  }

  statement {
    effect    = "Allow"
    resources = [module.sqs_queue["catalog"].queue_arn]
    actions = [
      "sqs:SendMessage",
      "sqs:ReceiveMessage",
      "sqs:DeleteMessage",
      "sqs:GetQueueUrl",
      "sqs:GetQueueAttributes",
    ]
  }
}

resource "aws_iam_policy" "lambda_sqs" {
  name   = "${local.application_id}_lambda_sqs"
  policy = data.aws_iam_policy_document.lambda_sqs.json
}

data "aws_iam_policy_document" "catalog_scheduler_assume_role" {
  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["scheduler.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "catalog_scheduler" {
  name               = "${local.application_id}_catalog_scheduler"
  assume_role_policy = data.aws_iam_policy_document.catalog_scheduler_assume_role.json
}

data "aws_iam_policy_document" "catalog_scheduler_sqs" {
  statement {
    effect    = "Allow"
    resources = [module.sqs_queue["catalog"].queue_arn]
    actions   = ["sqs:SendMessage"]
  }
}

resource "aws_iam_policy" "catalog_scheduler_sqs" {
  name   = "${local.application_id}_catalog_scheduler_sqs"
  policy = data.aws_iam_policy_document.catalog_scheduler_sqs.json
}

resource "aws_iam_role_policy_attachment" "catalog_scheduler_sqs" {
  role       = aws_iam_role.catalog_scheduler.name
  policy_arn = aws_iam_policy.catalog_scheduler_sqs.arn
}

resource "aws_scheduler_schedule" "catalog_refresh_pokemon" {
  name                         = "${local.application_id}_refresh_pokemon_catalog"
  description                  = "Queues the daily Pokémon catalog refresh"
  schedule_expression          = "cron(0 22 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"pokemon\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\"}",
        "MessageGroupId": "pokemon",
        "MessageDeduplicationId": "pokemon#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

resource "aws_scheduler_schedule" "catalog_refresh_pokemon_jp" {
  name                         = "${local.application_id}_refresh_pokemon_jp_catalog"
  description                  = "Queues the daily Japanese Pokémon catalog refresh"
  schedule_expression          = "cron(30 22 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"pokemon_jp\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\"}",
        "MessageGroupId": "pokemon_jp",
        "MessageDeduplicationId": "pokemon_jp#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

resource "aws_scheduler_schedule" "catalog_refresh_pokemon_cn" {
  name                         = "${local.application_id}_refresh_pokemon_cn_catalog"
  description                  = "Queues the daily Simplified Chinese Pokémon catalog snapshot"
  schedule_expression          = "cron(0 23 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"pokemon_cn\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\",\"schema_version\":2}",
        "MessageGroupId": "catalog_v2",
        "MessageDeduplicationId": "v2#pokemon_cn#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

resource "aws_scheduler_schedule" "catalog_refresh_v2_mtg" {
  name                         = "${local.application_id}_refresh_v2_mtg_catalog"
  description                  = "Queues the daily Magic v2 catalog snapshot"
  schedule_expression          = "cron(0 0 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"mtg\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\",\"schema_version\":2}",
        "MessageGroupId": "catalog_v2",
        "MessageDeduplicationId": "v2#mtg#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

resource "aws_scheduler_schedule" "catalog_refresh_v2_pokemon" {
  name                         = "${local.application_id}_refresh_v2_pokemon_catalog"
  description                  = "Queues the daily English Pokémon v2 catalog snapshot"
  schedule_expression          = "cron(0 1 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"pokemon\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\",\"schema_version\":2}",
        "MessageGroupId": "catalog_v2",
        "MessageDeduplicationId": "v2#pokemon#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

resource "aws_scheduler_schedule" "catalog_refresh_v2_pokemon_jp" {
  name                         = "${local.application_id}_refresh_v2_pokemon_jp_catalog"
  description                  = "Queues the daily Japanese Pokémon v2 catalog snapshot"
  schedule_expression          = "cron(30 1 * * ? *)"
  schedule_expression_timezone = "UTC"
  depends_on                   = [aws_iam_role_policy_attachment.catalog_scheduler_sqs]

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = "arn:aws:scheduler:::aws-sdk:sqs:sendMessage"
    role_arn = aws_iam_role.catalog_scheduler.arn
    input    = <<-JSON
      {
        "QueueUrl": "${module.sqs_queue["catalog"].queue_url}",
        "MessageBody": "{\"game\":\"pokemon_jp\",\"scheduled_at\":\"<aws.scheduler.scheduled-time>\",\"schema_version\":2}",
        "MessageGroupId": "catalog_v2",
        "MessageDeduplicationId": "v2#pokemon_jp#<aws.scheduler.scheduled-time>"
      }
    JSON

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 5
    }
  }
}

data "aws_iam_policy_document" "lambda_secretsmanager" {
  statement {
    effect = "Allow"

    resources = [
      aws_secretsmanager_secret.tcg_inventory.arn,
    ]

    actions = [
      "secretsmanager:GetSecretValue",
      "secretsmanager:PutSecretValue",
      "secretsmanager:DescribeSecret",
    ]
  }

  statement {
    effect    = "Allow"
    resources = ["*"]
    actions   = ["secretsmanager:ListSecrets"]
  }
}

resource "aws_iam_policy" "lambda_secretsmanager" {
  name   = "${local.application_id}_lambda_secretsmanager"
  policy = data.aws_iam_policy_document.lambda_secretsmanager.json
}

data "aws_iam_policy_document" "lambda_s3" {
  statement {
    effect    = "Allow"
    resources = [aws_s3_bucket.tcg_inventory.arn]
    actions   = ["s3:ListBucket"]
  }

  statement {
    effect = "Allow"

    resources = [
      "${aws_s3_bucket.tcg_inventory.arn}/*"
    ]

    actions = [
      "s3:PutObject",
      "s3:GetObject",
      "s3:DeleteObject",
    ]
  }

  statement {
    effect    = "Allow"
    resources = ["*"]
    actions   = ["s3:ListAllMyBuckets"]
  }
}

resource "aws_iam_policy" "lambda_s3" {
  name   = "${local.application_id}_lambda_s3"
  policy = data.aws_iam_policy_document.lambda_s3.json
}

data "aws_iam_policy_document" "scan_worker" {
  statement {
    effect = "Allow"

    resources = [
      aws_dynamodb_table.tcg_inventory.arn,
      "${aws_dynamodb_table.tcg_inventory.arn}/index/*",
    ]

    actions = [
      "dynamodb:ConditionCheckItem",
      "dynamodb:GetItem",
      "dynamodb:Query",
      "dynamodb:TransactWriteItems",
      "dynamodb:UpdateItem",
    ]
  }

  statement {
    effect    = "Allow"
    resources = ["${aws_s3_bucket.tcg_inventory.arn}/users/*/scans/*"]
    actions   = ["s3:GetObject"]
  }

  statement {
    effect    = "Allow"
    resources = [module.sqs_queue["scan_identification"].queue_arn]
    actions = [
      "sqs:DeleteMessage",
      "sqs:GetQueueAttributes",
      "sqs:GetQueueUrl",
      "sqs:ReceiveMessage",
      "sqs:SendMessage",
    ]
  }
}

resource "aws_iam_policy" "scan_worker" {
  name   = "${local.application_id}_scan_worker"
  policy = data.aws_iam_policy_document.scan_worker.json
}

module "scan_worker" {
  source = "../../infra/modules/container_lambda"

  application_id = local.application_id
  name           = "scan_worker"
  image_uri      = var.images["scan_worker"].uri
  memory_size    = 1769
  timeout        = 900
  architectures  = ["x86_64"]

  environment = {
    SCAN_TABLE_NAME       = aws_dynamodb_table.tcg_inventory.name
    SCAN_BUCKET_NAME      = aws_s3_bucket.tcg_inventory.bucket
    COLLECTORVISION_CACHE = "/opt/collectorvision"
  }

  role_policy_arns = {
    scan_worker = aws_iam_policy.scan_worker.arn
  }

  depends_on = [aws_ecr_repository_policy.scan_worker]
}
