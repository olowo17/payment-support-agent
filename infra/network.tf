# The network that comes with every AWS account
data "aws_vpc" "default" {
  default = true
}

# Two separate locations, so the load balancer works if one has a problem
data "aws_subnets" "default" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.default.id]
  }

  filter {
    name   = "default-for-az"
    values = ["true"]
  }

  filter {
    name   = "availability-zone"
    values = ["us-east-1a", "us-east-1b"]
  }
}

resource "aws_security_group" "load_balancer" {
  name        = "payment-support-load-balancer"
  description = "The load balancer"
  vpc_id      = data.aws_vpc.default.id
}

# AWS keeps this list of CloudFront's own addresses
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

resource "aws_vpc_security_group_ingress_rule" "cloudfront_to_load_balancer" {
  security_group_id = aws_security_group.load_balancer.id
  description       = "From CloudFront only"
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
  prefix_list_id    = data.aws_ec2_managed_prefix_list.cloudfront.id
}

resource "aws_vpc_security_group_egress_rule" "load_balancer_to_apps" {
  security_group_id            = aws_security_group.load_balancer.id
  description                  = "To the apps"
  ip_protocol                  = "tcp"
  from_port                    = 8080
  to_port                      = 8081
  referenced_security_group_id = aws_security_group.apps.id
}

# Worn by both apps, so the databases can recognise them
resource "aws_security_group" "apps" {
  name        = "payment-support-apps"
  description = "The two apps"
  vpc_id      = data.aws_vpc.default.id
}

resource "aws_vpc_security_group_ingress_rule" "load_balancer_to_apps" {
  security_group_id            = aws_security_group.apps.id
  description                  = "From the load balancer"
  ip_protocol                  = "tcp"
  from_port                    = 8080
  to_port                      = 8081
  referenced_security_group_id = aws_security_group.load_balancer.id
}

resource "aws_vpc_security_group_ingress_rule" "support_agent_to_payment_service" {
  security_group_id            = aws_security_group.apps.id
  description                  = "From support-agent to payment-service"
  ip_protocol                  = "tcp"
  from_port                    = 8080
  to_port                      = 8080
  referenced_security_group_id = aws_security_group.apps.id
}

resource "aws_vpc_security_group_egress_rule" "apps_out" {
  security_group_id = aws_security_group.apps.id
  description       = "The apps can call out, for example to Claude"
  ip_protocol       = "-1"
  cidr_ipv4         = "0.0.0.0/0"
}

resource "aws_security_group" "databases" {
  name        = "payment-support-databases"
  description = "The databases"
  vpc_id      = data.aws_vpc.default.id
}

# The only way in to the databases
resource "aws_vpc_security_group_ingress_rule" "apps_to_databases" {
  security_group_id            = aws_security_group.databases.id
  description                  = "PostgreSQL, from the apps only"
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
  referenced_security_group_id = aws_security_group.apps.id
}
