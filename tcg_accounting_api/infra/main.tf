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

variable "artifacts" {
  type = map(string)
}

locals {
  application_id = "tcg_accounting_api"
}

module "java_api" {
  source = "../../infra/modules/java_api"

  application_id = local.application_id
  domain_name    = "api.tcg-accounting.jordansimsmith.com"
  cors_origin    = "https://tcg-accounting.jordansimsmith.com"

  lambdas = {
    api = {
      handler  = "com.jordansimsmith.tcgaccounting.TcgAccountingApiHandler"
      artifact = var.artifacts["api"]
    }
  }

  endpoints = {
    find_financial_years = { path = "financial-years", method = "GET", lambda = "api" }
    get_financial_year   = { path = "financial-years/{financial_year}", method = "GET", lambda = "api" }
  }

  role_policy_arns = {
    dynamodb = aws_iam_policy.lambda_dynamodb.arn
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

data "aws_iam_policy_document" "lambda_dynamodb" {
  statement {
    resources = [aws_dynamodb_table.tcg_accounting.arn]
    actions   = ["dynamodb:GetItem", "dynamodb:Query"]
  }
}

resource "aws_iam_policy" "lambda_dynamodb" {
  name   = "${local.application_id}_lambda_dynamodb"
  policy = data.aws_iam_policy_document.lambda_dynamodb.json
}
