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

  # The state file is kept in AWS, so this Mac and GitHub share the same one
  backend "s3" {
    bucket = "payment-support-agent-state-809228743658"
    key    = "apps.tfstate"
    region = "us-east-1"

    # Stops two runs from changing things at the same time
    use_lockfile = true
  }
}

provider "aws" {
  region  = "us-east-1"
  profile = var.aws_profile

  # Refuses to run in any other account, such as work
  allowed_account_ids = ["809228743658"]

  default_tags {
    tags = {
      Project = "payment-support-agent"
    }
  }
}
