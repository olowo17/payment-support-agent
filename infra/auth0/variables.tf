variable "auth0_domain" {
  description = "Your Auth0 address, such as dev-abc123.us.auth0.com"
  type        = string
}

# Ephemeral means Terraform uses it once and never saves it
variable "test_password" {
  description = "The password for the test users. Only needed when creating them or changing it"
  type        = string
  default     = null
  sensitive   = true
  ephemeral   = true
}
