# The network that comes with every AWS account
data "aws_vpc" "default" {
  default = true
}

# Worn by both apps, so the databases can recognise them
resource "aws_security_group" "apps" {
  name        = "payment-support-apps"
  description = "The two apps"
  vpc_id      = data.aws_vpc.default.id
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
