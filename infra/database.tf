locals {
  # Each app has its own database. The name is also its username
  databases = {
    payment-service = "payments"
    support-agent   = "support"
  }
}

resource "random_password" "database" {
  for_each = local.databases

  length  = 32
  special = false
}

resource "aws_db_instance" "app" {
  for_each = local.databases

  identifier     = each.key
  engine         = "postgres"
  engine_version = "17"
  instance_class = "db.t4g.micro"

  allocated_storage = 20
  storage_type      = "gp3"
  storage_encrypted = true

  db_name  = each.value
  username = each.value
  password = random_password.database[each.key].result

  publicly_accessible    = false
  vpc_security_group_ids = [aws_security_group.databases.id]

  # Only test data, so no backups, and nothing is kept after terraform destroy
  backup_retention_period = 0
  skip_final_snapshot     = true
}

# Kept encrypted, for the apps to read when they start
resource "aws_ssm_parameter" "database_password" {
  for_each = local.databases

  name  = "/payment-support-agent/${each.key}/database-password"
  type  = "SecureString"
  value = random_password.database[each.key].result
}
