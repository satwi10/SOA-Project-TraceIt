output "public_ip" {
  description = "Elastic IP assigned to the TraceIt EC2 instance"
  value       = aws_eip.traceit.public_ip
}

output "app_url" {
  description = "Public HTTP URL of the TraceIt Logistics web application"
  value       = "http://${aws_eip.traceit.public_ip}"
}

output "ssh_command" {
  description = "SSH command to connect to the EC2 instance"
  value       = "ssh -i ~/.ssh/id_ed25519 ubuntu@${aws_eip.traceit.public_ip}"
}

output "instance_id" {
  description = "EC2 Instance ID"
  value       = aws_instance.traceit.id
}

output "ssm_parameter_paths" {
  description = "SSM Parameter Store paths holding generated secrets"
  value = [
    aws_ssm_parameter.db_password.name,
    aws_ssm_parameter.jwt_secret.name,
    aws_ssm_parameter.gateway_internal_secret.name,
    aws_ssm_parameter.admin_password.name,
  ]
  sensitive = true
}
