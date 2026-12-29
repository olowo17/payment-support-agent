resource "aws_lb" "main" {
  name            = "payment-support-agent"
  internal        = true # Not on the internet. Only CloudFront can reach it
  security_groups = [aws_security_group.load_balancer.id]
  subnets         = data.aws_subnets.default.ids

  # Claude can take a while to answer
  idle_timeout = 180
}

# The running copies of each app
resource "aws_lb_target_group" "app" {
  for_each = local.apps

  name                 = each.key
  port                 = each.value.port
  protocol             = "HTTP"
  target_type          = "ip"
  vpc_id               = data.aws_vpc.default.id
  deregistration_delay = 30

  # The web page, or "please log in", means the app is up
  health_check {
    path    = "/"
    matcher = "200,401"
  }
}

# Requests go to payment-service...
resource "aws_lb_listener" "main" {
  load_balancer_arn = aws_lb.main.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.app["payment-service"].arn
  }
}

# ...except for the web page, the chat and the claim reviewer
resource "aws_lb_listener_rule" "support_agent" {
  listener_arn = aws_lb_listener.main.arn
  priority     = 1

  condition {
    path_pattern {
      values = ["/", "/page/*", "/support/*", "/refund-claims/*/review"]
    }
  }

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.app["support-agent"].arn
  }
}
