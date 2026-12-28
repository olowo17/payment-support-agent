# The address of both apps
output "app_url" {
  value = "https://${aws_cloudfront_distribution.main.domain_name}"
}
