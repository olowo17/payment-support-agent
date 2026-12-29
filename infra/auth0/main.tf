# The logins, kept by Auth0. Run by hand, like the setup folder, so GitHub needs no Auth0 key

terraform {
  required_version = ">= 1.11"

  required_providers {
    auth0 = {
      source  = "auth0/auth0"
      version = "~> 1.66"
    }
  }

  backend "s3" {
    bucket       = "payment-support-agent-state-809228743658"
    key          = "auth0.tfstate"
    region       = "us-east-1"
    use_lockfile = true
  }
}

# Uses the sign-in from "auth0 login"
provider "auth0" {
  domain    = var.auth0_domain
  cli_login = true
}
