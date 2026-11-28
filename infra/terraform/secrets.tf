resource "random_password" "db_password" {
  length  = 32
  special = false
}

resource "random_password" "jwt_secret" {
  length  = 64
  special = false
}

resource "random_password" "gateway_internal_secret" {
  length  = 48
  special = false
}

resource "random_password" "admin_password" {
  length           = 20
  special          = true
  override_special = "!@#%^&*_-+"
}

locals {
  ssm_prefix = "/traceit/${var.environment}"
}

resource "aws_ssm_parameter" "db_password" {
  name        = "${local.ssm_prefix}/DB_PASSWORD"
  description = "PostgreSQL password for TraceIt microservices"
  type        = "SecureString"
  value       = random_password.db_password.result

  tags = {
    Project = var.project_name
  }
}

resource "aws_ssm_parameter" "jwt_secret" {
  name        = "${local.ssm_prefix}/JWT_SECRET"
  description = "HS256 JWT signing secret (64 chars)"
  type        = "SecureString"
  value       = random_password.jwt_secret.result

  tags = {
    Project = var.project_name
  }
}

resource "aws_ssm_parameter" "gateway_internal_secret" {
  name        = "${local.ssm_prefix}/GATEWAY_INTERNAL_SECRET"
  description = "Internal X-Gateway-Secret shared between API Gateway and backend services"
  type        = "SecureString"
  value       = random_password.gateway_internal_secret.result

  tags = {
    Project = var.project_name
  }
}

resource "aws_ssm_parameter" "admin_password" {
  name        = "${local.ssm_prefix}/ADMIN_PASSWORD"
  description = "Seeded administrator password for auth-service"
  type        = "SecureString"
  value       = random_password.admin_password.result

  tags = {
    Project = var.project_name
  }
}

data "aws_iam_policy_document" "ec2_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "traceit_ec2" {
  count              = var.use_existing_instance_profile ? 0 : 1
  name               = "${var.project_name}-${var.environment}-ec2-role"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume_role.json

  tags = {
    Project = var.project_name
  }
}

data "aws_iam_policy_document" "ssm_read_traceit_secrets" {
  statement {
    sid    = "ReadTraceItSSMParametersOnly"
    effect = "Allow"
    actions = [
      "ssm:GetParameter",
      "ssm:GetParameters"
    ]
    resources = [
      aws_ssm_parameter.db_password.arn,
      aws_ssm_parameter.jwt_secret.arn,
      aws_ssm_parameter.gateway_internal_secret.arn,
      aws_ssm_parameter.admin_password.arn
    ]
  }
}

resource "aws_iam_role_policy" "ssm_read_traceit_secrets" {
  count  = var.use_existing_instance_profile ? 0 : 1
  name   = "${var.project_name}-${var.environment}-ssm-read"
  role   = aws_iam_role.traceit_ec2[0].id
  policy = data.aws_iam_policy_document.ssm_read_traceit_secrets.json
}

resource "aws_iam_instance_profile" "traceit_ec2" {
  count = var.use_existing_instance_profile ? 0 : 1
  name  = "${var.project_name}-${var.environment}-instance-profile"
  role  = aws_iam_role.traceit_ec2[0].name

  tags = {
    Project = var.project_name
  }
}
