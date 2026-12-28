# Your Claude key. Terraform only makes the space for it: you add the real one yourself,
# so it never ends up in these files or in the state file
resource "aws_ssm_parameter" "claude_key" {
  name             = "/payment-support-agent/support-agent/claude-key"
  type             = "SecureString"
  value_wo         = "not-set"
  value_wo_version = 1
}

import {
  to = aws_ssm_parameter.claude_key
  id = "/payment-support-agent/support-agent/claude-key"
}
