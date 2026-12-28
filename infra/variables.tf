variable "my_ip" {
  description = "The only internet address that can reach the apps"
  type        = string
}

variable "image_tag" {
  description = "The version of the apps to run, which is the commit they were built from"
  type        = string
}
