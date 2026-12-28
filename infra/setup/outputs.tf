# The addresses to upload the images to
output "image_stores" {
  value = { for name, store in aws_ecr_repository.app : name => store.repository_url }
}
