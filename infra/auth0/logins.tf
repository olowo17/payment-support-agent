locals {
  # From infra/setup. Both apps have it in application-auth0.yaml too
  app_url = "https://d3411ernmmkxp7.cloudfront.net"

  users = {
    alice = "customer"
    ben   = "customer"
    chloe = "customer"
    dan   = "customer"
    ella  = "customer"
    sam   = "staff"
  }
}

# The list of people who can log in. Nobody can add themselves
resource "auth0_connection" "users" {
  name     = "payment-support-users"
  strategy = "auth0"

  options {
    disable_signup = true
  }
}

resource "auth0_user" "test" {
  for_each = local.users

  connection_name = auth0_connection.users.name
  user_id         = each.key
  email           = "${each.key}@example.com"
  email_verified  = true

  # Never saved in the state file. Add 1 to the version to change it.
  # "not-set" is only there so Terraform can run without the password. Auth0 refuses it as too short
  password_wo         = coalesce(var.test_password, "not-set")
  password_wo_version = 1

  # Only we can change this, not the person themselves
  app_metadata = jsonencode({ role = each.value })

  # Auth0 refuses new people until an app can use the list
  depends_on = [auth0_connection_clients.users]
}

# Runs at every login. It adds the role to the token, so our apps know what the person can do
resource "auth0_action" "add_role" {
  name    = "add-role"
  runtime = "node22"
  deploy  = true

  supported_triggers {
    id      = "post-login"
    version = "v3"
  }

  code = <<-EOT
    exports.onExecutePostLogin = async (event, api) => {
      const role = event.user.app_metadata.role;
      if (!role) {
        api.access.deny('This account has no role');
        return;
      }
      // Auth0 needs the name to look like a web address. Nothing is ever opened there
      api.accessToken.setCustomClaim('https://payment-support-agent/role', role);
    };
  EOT
}

resource "auth0_trigger_actions" "login" {
  trigger = "post-login"

  actions {
    id           = auth0_action.add_role.id
    display_name = auth0_action.add_role.name
  }
}

# What the tokens are for. Our apps refuse a token made for anything else
resource "auth0_resource_server" "payments" {
  name = "Payment support"

  # Claude will ask for a token with this exact address
  identifier     = "${local.app_url}/mcp"
  signing_alg    = "RS256"
  token_lifetime = 3600

  # Lets Claude stay logged in when a token runs out
  allow_offline_access = true
}

# Lets us log in and get a token from the terminal
resource "auth0_client" "terminal" {
  name            = "Terminal"
  app_type        = "native"
  oidc_conformant = true
  grant_types     = ["authorization_code"]
  callbacks       = ["http://localhost:8484"]

  jwt_configuration {
    alg = "RS256"
  }
}

# Lets Claude use the payment tools for someone who has logged in
resource "auth0_client" "claude" {
  name            = "Claude"
  app_type        = "native"
  oidc_conformant = true
  grant_types     = ["authorization_code", "refresh_token"]
  callbacks       = ["https://claude.ai/api/mcp/auth_callback"]

  jwt_configuration {
    alg = "RS256"
  }

  # After 7 days, Claude has to ask you to log in again. Each refresh token works only once
  refresh_token {
    rotation_type       = "rotating"
    expiration_type     = "expiring"
    token_lifetime      = 604800
    idle_token_lifetime = 259200
    leeway              = 30
  }
}

# The web page. People log in on Auth0's page and are sent back to ours
resource "auth0_client" "web" {
  name                = "Web page"
  app_type            = "spa"
  oidc_conformant     = true
  grant_types         = ["authorization_code", "refresh_token"]
  callbacks           = ["${local.app_url}/"]
  allowed_logout_urls = ["${local.app_url}/"]
  web_origins         = [local.app_url]

  jwt_configuration {
    alg = "RS256"
  }

  # People log in again each day
  refresh_token {
    rotation_type       = "rotating"
    expiration_type     = "expiring"
    token_lifetime      = 86400
    idle_token_lifetime = 28800
    leeway              = 30
  }
}

# Which apps these people can log in to
resource "auth0_connection_clients" "users" {
  connection_id   = auth0_connection.users.id
  enabled_clients = [auth0_client.terminal.id, auth0_client.claude.id, auth0_client.web.id]
}

# Auth0 comes with its own list of people and Google login, and adds them to every new app.
# Leaving both with no apps means only our list can be used
data "auth0_connection" "built_in" {
  for_each = toset(["Username-Password-Authentication", "google-oauth2"])
  name     = each.key
}

resource "auth0_connection_clients" "built_in" {
  for_each = data.auth0_connection.built_in

  connection_id   = each.value.id
  enabled_clients = []

  # Auth0 adds each app when it's created, so this has to come after
  depends_on = [auth0_client.terminal, auth0_client.claude, auth0_client.web]
}

# They already exist, so take them over instead of creating them
import {
  for_each = data.auth0_connection.built_in
  to       = auth0_connection_clients.built_in[each.key]
  id       = each.value.id
}
