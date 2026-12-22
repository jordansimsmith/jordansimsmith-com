variable "application_id" {
  type = string
}

variable "bootstrap_jar" {
  type = string
}

variable "lambdas" {
  type = map(object({
    handler     = string
    memory_size = optional(number, 1769)
    timeout     = optional(number, 10)
  }))
}

variable "role_policy_arns" {
  type    = map(string)
  default = {}
}
