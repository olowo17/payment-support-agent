resource "aws_lb" "main" {
  name            = "payment-support-agent"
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

  # "Please log in" means the app is up
  health_check {
    path    = "/"
    matcher = "401"
  }
}

# Sends each port to its app
resource "aws_lb_listener" "app" {
  for_each = local.apps

  load_balancer_arn = aws_lb.main.arn
  port              = each.value.port
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.app[each.key].arn
  }
}
