resource "aws_security_group" "traceit" {
  name        = "${var.project_name}-${var.environment}-sg"
  description = "Security group for TraceIt Logistics EC2 host: only HTTP (80) public and SSH (22) from admin IP"
  vpc_id      = aws_vpc.traceit.id

  ingress {
    description = "Allow public HTTP traffic to Nginx reverse proxy"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Allow SSH access only from administrator IP"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.ssh_allowed_cidr]
  }

  egress {
    description = "Allow all outbound traffic for OS updates, Docker image builds, Git clone, and SSM"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name    = "${var.project_name}-${var.environment}-sg"
    Project = var.project_name
  }
}
