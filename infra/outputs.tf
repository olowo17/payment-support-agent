# The addresses to upload the images to
output "image_stores" {
  value = { for name, store in aws_ecr_repository.app : name => store.repository_url }
}

# The addresses of the apps
output "app_urls" {
  value = { for name, app in local.apps : name => "http://${aws_lb.main.dns_name}:${app.port}" }
}
