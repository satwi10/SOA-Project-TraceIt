variable "aws_region" {
  description = "AWS region to deploy TraceIt Logistics into"
  type        = string
  default     = "eu-north-1"
}

variable "project_name" {
  description = "Project tag applied to all AWS resources"
  type        = string
  default     = "TraceIt"
}

variable "environment" {
  description = "Deployment environment name (used in resource names and SSM paths)"
  type        = string
  default     = "prod"
}

variable "instance_type" {
  description = "EC2 instance type (8 GiB RAM). Verified m7i-flex.large in eu-north-1; fallback t3.large."
  type        = string
  default     = "m7i-flex.large"
}

variable "ssh_allowed_cidr" {
  description = "Your public IPv4 CIDR allowed to SSH (port 22), e.g. 203.0.113.10/32. Must NOT be 0.0.0.0/0."
  type        = string

  validation {
    condition     = var.ssh_allowed_cidr != "0.0.0.0/0" && var.ssh_allowed_cidr != "::/0" && can(cidrhost(var.ssh_allowed_cidr, 0))
    error_message = "ssh_allowed_cidr must be a valid specific CIDR (e.g. YOUR_IP/32) and must not be 0.0.0.0/0 or ::/0."
  }
}

variable "public_key_path" {
  description = "Path to an existing SSH public key file (.pub) to register as the EC2 Key Pair"
  type        = string
  default     = "~/.ssh/id_ed25519.pub"
}

variable "repo_url" {
  description = "GitHub repository URL to clone during EC2 bootstrap"
  type        = string
  default     = "https://github.com/satwi10/SOA-Project-TraceIt.git"
}

variable "repo_branch" {
  description = "Git branch to deploy"
  type        = string
  default     = "main"
}

variable "root_volume_size_gb" {
  description = "Size of the encrypted gp3 root EBS volume in GiB"
  type        = number
  default     = 30
}

variable "use_existing_instance_profile" {
  description = "Set true only in AWS Academy Learner Lab where IAM role creation is blocked"
  type        = bool
  default     = false
}

variable "existing_instance_profile_name" {
  description = "Pre-provisioned IAM instance profile name when use_existing_instance_profile is true"
  type        = string
  default     = "LabInstanceProfile"
}
