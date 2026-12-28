terraform {
  required_version = ">= 1.11"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.0"
    }
  }
}

provider "aws" {
  region  = "us-east-1"
  profile = "personal"

  # Refuses to run in any other account, such as work
  allowed_account_ids = ["809228743658"]

  default_tags {
    tags = {
      Project = "payment-support-agent"
    }
  }
}