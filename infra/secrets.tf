# Your Claude key. Terraform only makes the space for it: you add the real one yourself,
# so it never ends up in these files or in the state file
resource "aws_ssm_parameter" "claude_key" {
  name             = "/payment-support-agent/support-agent/claude-key"
  type             = "SecureString"
  value_wo         = "not-set"
  value_wo_version = 1
}

# What ECS may do to start each app: download its image, write its logs and read its own secrets
resource "aws_iam_role" "start_app" {
  for_each = local.apps

  name = "start-${each.key}"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { Service = "ecs-tasks.amazonaws.com" }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "start_app" {
  for_each = local.apps

  role       = aws_iam_role.start_app[each.key].name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

resource "aws_iam_role_policy" "read_secrets" {
  for_each = local.apps

  name = "read-secrets"
  role = aws_iam_role.start_app[each.key].name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = "ssm:GetParameters"
      Resource = concat([aws_ssm_parameter.database_password[each.key].arn], values(each.value.secrets))
    }]
  })
}
