# Used to log in from the terminal
output "terminal_client_id" {
  value = auth0_client.terminal.id
}

output "api" {
  value = auth0_resource_server.payments.identifier
}

# Typed into Claude when adding the connector. It isn't a secret
output "claude_client_id" {
  value = auth0_client.claude.id
}

# Goes in application-auth0.yaml in support-agent. It isn't a secret either
output "web_client_id" {
  value = auth0_client.web.id
}
