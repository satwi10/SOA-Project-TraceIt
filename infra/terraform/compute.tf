data "aws_ami" "ubuntu_24_04" {
  most_recent = true
  owners      = ["099720109477"] # Canonical

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

resource "aws_key_pair" "traceit" {
  key_name   = "${var.project_name}-${var.environment}-key"
  public_key = file(pathexpand(var.public_key_path))

  tags = {
    Name    = "${var.project_name}-${var.environment}-key"
    Project = var.project_name
  }
}

resource "aws_instance" "traceit" {
  ami                         = data.aws_ami.ubuntu_24_04.id
  instance_type               = var.instance_type
  subnet_id                   = aws_subnet.public.id
  vpc_security_group_ids      = [aws_security_group.traceit.id]
  key_name                    = aws_key_pair.traceit.key_name
  associate_public_ip_address = true
  iam_instance_profile        = var.use_existing_instance_profile ? var.existing_instance_profile_name : aws_iam_instance_profile.traceit_ec2[0].name

  metadata_options {
    http_endpoint               = "enabled"
    http_tokens                 = "required" # Enforce IMDSv2
    http_put_response_hop_limit = 2
  }

  root_block_device {
    volume_type           = "gp3"
    volume_size           = var.root_volume_size_gb
    encrypted             = true
    delete_on_termination = true
  }

  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    aws_region  = var.aws_region
    ssm_prefix  = local.ssm_prefix
    repo_url    = var.repo_url
    repo_branch = var.repo_branch
  })

  user_data_replace_on_change = true

  tags = {
    Name    = "${var.project_name}-${var.environment}-ec2"
    Project = var.project_name
  }
}

resource "aws_eip" "traceit" {
  domain = "vpc"

  tags = {
    Name    = "${var.project_name}-${var.environment}-eip"
    Project = var.project_name
  }
}

resource "aws_eip_association" "traceit" {
  instance_id   = aws_instance.traceit.id
  allocation_id = aws_eip.traceit.id
}
