# Used to log in from the terminal
output "terminal_client_id" {
  value = auth0_client.terminal.id
}

output "api" {
  value = auth0_resource_server.payments.identifier
}
