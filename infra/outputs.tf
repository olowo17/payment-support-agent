# The addresses of the apps
output "app_urls" {
  value = { for name, app in local.apps : name => "http://${aws_lb.main.dns_name}:${app.port}" }
}
