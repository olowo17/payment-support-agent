# The front door: a free https address, which passes requests on to the load balancer.
# It's kept here because a new one gets a new address, and the logins only work with this one.
# So it stays when the apps are switched off, and it costs nothing while it waits
resource "aws_cloudfront_distribution" "main" {
  comment     = "payment-support-agent"
  enabled     = var.apps_online
  price_class = "PriceClass_100"

  origin {
    origin_id   = "load-balancer"
    domain_name = var.apps_online ? data.aws_lb.apps[0].dns_name : "example.com"

    dynamic "vpc_origin_config" {
      for_each = aws_cloudfront_vpc_origin.load_balancer
      content {
        vpc_origin_id = vpc_origin_config.value.id

        # Claude can take a while to answer. This is the longest CloudFront allows
        origin_read_timeout = 120
      }
    }

    # CloudFront always needs somewhere to point, even while it's switched off
    dynamic "custom_origin_config" {
      for_each = var.apps_online ? [] : ["off"]
      content {
        http_port              = 80
        https_port             = 443
        origin_protocol_policy = "https-only"
        origin_ssl_protocols   = ["TLSv1.2"]
      }
    }
  }

  default_cache_behavior {
    target_origin_id = "load-balancer"
    allowed_methods  = ["GET", "HEAD", "OPTIONS", "PUT", "POST", "PATCH", "DELETE"]
    cached_methods   = ["GET", "HEAD"]

    # Refuses plain http, so a password is never accepted without encryption
    viewer_protocol_policy = "https-only"

    # Never keeps a copy of an answer, and passes the login on to the apps
    cache_policy_id          = data.aws_cloudfront_cache_policy.no_caching.id
    origin_request_policy_id = data.aws_cloudfront_origin_request_policy.pass_everything_on.id

    function_association {
      event_type   = "viewer-request"
      function_arn = aws_cloudfront_function.only_me.arn
    }
  }

  restrictions {
    geo_restriction {
      restriction_type = "none"
    }
  }

  # The free certificate for the cloudfront.net address
  viewer_certificate {
    cloudfront_default_certificate = true
  }

  # Deleting it would lose the address for good
  lifecycle {
    prevent_destroy = true
  }
}

# Made in the infra folder
data "aws_lb" "apps" {
  count = var.apps_online ? 1 : 0
  name  = "payment-support-agent"
}

# A private way from CloudFront to the load balancer
resource "aws_cloudfront_vpc_origin" "load_balancer" {
  count = var.apps_online ? 1 : 0

  vpc_origin_endpoint_config {
    name                   = "payment-support-agent"
    arn                    = data.aws_lb.apps[0].arn
    http_port              = 80
    https_port             = 443
    origin_protocol_policy = "http-only"

    origin_ssl_protocols {
      items    = ["TLSv1.2"]
      quantity = 1
    }
  }

  # When it goes away, the front door lets go of it first. AWS won't delete it while it's in use
  lifecycle {
    create_before_destroy = true
  }
}

# Turns everyone else away before they reach the apps. The exception is Claude, which can only
# reach the payment tools and the page that says how to log in. It still needs a login after that.
# Its addresses are listed at https://platform.claude.com/docs/en/api/ip-addresses
resource "aws_cloudfront_function" "only_me" {
  name    = "payment-support-agent-only-me"
  runtime = "cloudfront-js-2.0"
  code    = <<-EOT
    function handler(event) {
      var uri = event.request.uri;
      var ip = event.viewer.ip;
      var n = ip.split('.').map(Number);

      var isMe = ip === '${var.my_ip}';
      // 160.79.104.0/21 and 153.61.216.0/21
      var isClaude = (n[0] === 160 && n[1] === 79 && n[2] >= 104 && n[2] <= 111)
        || (n[0] === 153 && n[1] === 61 && n[2] >= 216 && n[2] <= 223);
      var isForClaude = uri === '/mcp' || uri.startsWith('/.well-known/oauth-protected-resource');

      if (isMe || (isClaude && isForClaude)) {
        return event.request;
      }
      return { statusCode: 403, statusDescription: 'Forbidden' };
    }
  EOT
}

# Two ready-made settings from AWS
data "aws_cloudfront_cache_policy" "no_caching" {
  name = "Managed-CachingDisabled"
}

data "aws_cloudfront_origin_request_policy" "pass_everything_on" {
  name = "Managed-AllViewer"
}
