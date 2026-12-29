# CloudFront is looked after in infra/setup now. This forgets it here without deleting it.
# This file can be deleted after the next deploy
removed {
  from = aws_cloudfront_distribution.main
  lifecycle {
    destroy = false
  }
}

removed {
  from = aws_cloudfront_vpc_origin.load_balancer
  lifecycle {
    destroy = false
  }
}

removed {
  from = aws_cloudfront_function.only_me
  lifecycle {
    destroy = false
  }
}
