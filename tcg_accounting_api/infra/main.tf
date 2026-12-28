terraform {
  backend "s3" {
    bucket = "jordansimsmith-terraform"
    key    = "tcg_accounting_api/infra/terraform.tfstate"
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

variable "bootstrap_jar" {
  type = string
}

locals {
  application_id = "tcg_accounting_api"
}

module "java_api" {
  source = "../../infra/modules/java_api"

  application_id = local.application_id
  bootstrap_jar  = var.bootstrap_jar
  domain_name    = "api.tcg-accounting.jordansimsmith.com"
  cors_origin    = "https://tcg-accounting.jordansimsmith.com"

  lambdas = {
    imports_worker = {
      handler = "com.jordansimsmith.tcgaccounting.imports.worker.ImportsWorkerHandler"
      timeout = 900
    }
    api = {
      handler = "com.jordansimsmith.tcgaccounting.TcgAccountingApiHandler"
    }
  }

  endpoints = {
    create_import        = { path = "imports", method = "POST", lambda = "api" }
    find_imports         = { path = "imports", method = "GET", lambda = "api" }
    get_import           = { path = "imports/{import_id}", method = "GET", lambda = "api" }
    find_import_rows     = { path = "imports/{import_id}/rows", method = "GET", lambda = "api" }
    find_financial_years = { path = "financial-years", method = "GET", lambda = "api" }
    get_financial_year   = { path = "financial-years/{financial_year}", method = "GET", lambda = "api" }
  }

  role_policy_arns = {
    lambda = aws_iam_policy.lambda.arn
  }

  providers = {
    aws.us_east_1 = aws.us_east_1
  }

  depends_on = [aws_dynamodb_table.tcg_accounting]
}

resource "aws_dynamodb_table" "tcg_accounting" {
  name         = "tcg_accounting"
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

  point_in_time_recovery {
    enabled = true
  }
}

resource "aws_s3_bucket" "import_sources" {
  bucket = "tcg-accounting-import-sources"
}

resource "aws_s3_bucket_public_access_block" "import_sources" {
  bucket                  = aws_s3_bucket.import_sources.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "import_sources" {
  bucket = aws_s3_bucket.import_sources.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_versioning" "import_sources" {
  bucket = aws_s3_bucket.import_sources.id
  versioning_configuration { status = "Enabled" }
}

module "imports_queue" {
  source                      = "../../infra/modules/sqs_queue"
  name                        = "tcg_accounting_imports"
  fifo                        = true
  dlq                         = true
  content_based_deduplication = false
  max_receive_count           = 5
  visibility_timeout_seconds  = 960
  lambda_trigger              = { function_arn = module.java_api.lambda_aliases["imports_worker"].arn, batch_size = 1 }
}

data "aws_iam_policy_document" "lambda" {
  statement {
    resources = [aws_dynamodb_table.tcg_accounting.arn]
    actions   = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:TransactWriteItems", "dynamodb:BatchGetItem"]
  }

  statement {
    resources = ["${aws_s3_bucket.import_sources.arn}/*"]
    actions   = ["s3:PutObject", "s3:GetObject"]
  }

  statement {
    resources = [module.imports_queue.queue_arn]
    actions   = ["sqs:GetQueueUrl", "sqs:GetQueueAttributes", "sqs:SendMessage", "sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:ChangeMessageVisibility"]
  }
}

resource "aws_iam_policy" "lambda" {
  name   = "${local.application_id}_lambda"
  policy = data.aws_iam_policy_document.lambda.json
}
