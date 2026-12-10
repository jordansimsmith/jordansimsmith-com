terraform {
  required_providers {
    aws = {
      source                = "hashicorp/aws"
      version               = "= 6.75.0"
      configuration_aliases = [aws.us_east_1]
    }
  }

  required_version = ">= 1.9.0"
}
