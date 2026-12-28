# A store for each app's Docker images
resource "aws_ecr_repository" "app" {
  for_each = toset(["payment-service", "support-agent"])
  name     = each.key

  # A version can't be replaced once it's uploaded
  image_tag_mutability = "IMMUTABLE"

  # Lets terraform destroy delete a store that still has images in it
  force_delete = true
}

resource "aws_ecr_lifecycle_policy" "app" {
  for_each = aws_ecr_repository.app

  repository = each.value.name

  policy = jsonencode({
    rules = [{
      rulePriority = 1
      selection = {
        tagStatus   = "any"
        countType   = "imageCountMoreThan"
        countNumber = 5
      }
      action = { type = "expire" }
    }]
  })
}
# They already exist, so take them over instead of creating them
import {
  for_each = toset(["payment-service", "support-agent"])
  to       = aws_ecr_repository.app[each.key]
  id       = each.key
}

import {
  for_each = toset(["payment-service", "support-agent"])
  to       = aws_ecr_lifecycle_policy.app[each.key]
  id       = each.key
}
