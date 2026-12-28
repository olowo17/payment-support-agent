# The image stores, which are created in the setup folder
data "aws_ecr_repository" "app" {
  for_each = local.apps

  name = each.key
}

# The newest version we've uploaded
data "aws_ecr_image" "newest" {
  repository_name = "payment-service"
  most_recent     = true
}

# They moved to the setup folder, so stop managing them here but don't delete them
removed {
  from = aws_ecr_repository.app

  lifecycle {
    destroy = false
  }
}

removed {
  from = aws_ecr_lifecycle_policy.app

  lifecycle {
    destroy = false
  }
}
