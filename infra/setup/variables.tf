variable "my_ip" {
  description = "The only internet address that can reach the apps"
  type        = string
}

variable "apps_online" {
  description = "Set this to false before switching the apps off, so CloudFront lets go of the load balancer"
  type        = bool
  default     = true
}
