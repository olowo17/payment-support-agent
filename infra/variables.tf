variable "my_ip" {
  description = "The only internet address that can reach the apps"
  type        = string
}

variable "image_tag" {
  description = "The version of the apps to run, which is the commit they were built from. The newest if left out"
  type        = string
  default     = null
}

variable "aws_profile" {
  description = "The AWS sign-in to use on this Mac. GitHub leaves it out, because it has its own"
  type        = string
  default     = null
}
