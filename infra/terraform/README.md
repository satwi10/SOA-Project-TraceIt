# TraceIt Logistics — Terraform AWS Deployment

Provisions a single-EC2 production environment (`Ubuntu 24.04 LTS`, `m7i-flex.large` 8 GiB RAM, 30 GiB encrypted `gp3` volume, Elastic IP) in a dedicated VPC, with secrets stored in AWS SSM Parameter Store (`SecureString`) and read by the instance via a least-privilege IAM role.

## Quick Start

```bash
cd infra/terraform
cp terraform.tfvars.example terraform.tfvars
# Edit terraform.tfvars: set ssh_allowed_cidr to YOUR_PUBLIC_IP/32

terraform init
terraform validate
terraform plan -out=tfplan
# Review plan, then:
terraform apply tfplan
```

## Outputs
- `app_url` — `http://<elastic-ip>`
- `public_ip` — Elastic IP
- `ssh_command` — SSH command for administration and Eureka tunneling (`ssh -L 8761:localhost:8761 ...`)
- `instance_id` — EC2 instance ID
