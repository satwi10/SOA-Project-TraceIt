# TraceIt Logistics — AWS Cloud Deployment Guide

This guide describes how to deploy **TraceIt Logistics** to AWS on a single Ubuntu 24.04 LTS EC2 instance (`m7i-flex.large`, 8 GiB RAM) using **Docker Compose** and **Terraform**.

---

## 🏛️ Cloud Architecture

```mermaid
flowchart LR
    User["User / Browser"] -->|"HTTP :80"| EIP["Elastic IP"]
    Admin["Admin SSH"] -->|"TCP :22 (Admin IP/32 only)"| EIP
    EIP --> SG["Security Group<br/>(80 public, 22 admin CIDR)"]
    subgraph VPC["Dedicated VPC (10.20.0.0/16) / Public Subnet (10.20.1.0/24)"]
        SG --> EC2["EC2 Ubuntu 24.04 LTS<br/>(m7i-flex.large, 8 GiB RAM, 30 GB gp3)"]
        subgraph Docker["Docker Compose (traceit-network)"]
            Nginx["frontend (Nginx :80)<br/>SPA + /api/ reverse proxy"] --> GW["api-gateway (:8080)"]
            GW --> Auth["auth-service (:8081)"]
            GW --> Ship["shipment-service (:8082)"]
            GW --> Track["tracking-service (:8083)"]
            GW --> Notif["notification-service (:8084)"]
            GW -.-> Eureka["eureka-server (:8761)"]
            Auth --> PG["postgres:17-alpine (:5432)<br/>volume: postgres_data"]
            Ship --> PG
            Track --> PG
            Notif --> PG
        end
    end
    EC2 -->|"IAM Role (least-privilege)"| SSM["AWS SSM Parameter Store<br/>(SecureString Secrets)"]
```

- **Public surface:** Only port `80` (Nginx) is open to `0.0.0.0/0`; port `22` (SSH) is restricted to `ssh_allowed_cidr` (`YOUR_IP/32`). Ports `8080–8084`, `8761`, and `5432` are **not** exposed publicly.
- **Secrets:** Generated via `random_password` and stored in AWS SSM Parameter Store (`SecureString`). `user_data` fetches them at boot into `/opt/traceit/.env` (`chmod 600`).

---

## 📋 Prerequisites

1. **Terraform** `~> 1.17.0` (`terraform -version`)
2. **AWS CLI v2** configured with credentials (`aws sts get-caller-identity`)
3. **Existing SSH key pair** (public key at `~/.ssh/id_ed25519.pub` or another `.pub` file)
4. **Your public IPv4 CIDR** (`curl https://checkip.amazonaws.com`)

---

## 🚀 Deployment Steps (`init` / `plan` / `apply`)

```bash
cd infra/terraform
cp terraform.tfvars.example terraform.tfvars
# Edit terraform.tfvars: set ssh_allowed_cidr = "<YOUR_PUBLIC_IP>/32"

terraform init
terraform fmt -check
terraform validate
terraform plan -out=tfplan

# Review the plan output, then apply:
terraform apply tfplan
```

Bootstrap takes ~4–6 minutes on first boot (installing Docker Engine, cloning the repository, fetching SSM secrets, building the 7 Docker images, and starting the stack).

### Verify Deployment

```bash
APP_URL=$(terraform output -raw app_url)

# 1. Check frontend & API through Nginx
curl -i "$APP_URL/"

# 2. Seed demo data & run lifecycle tests against the public URL
cd ../..
BASE_URL="$APP_URL" node scripts/seed_demo_data.js
BASE_URL="$APP_URL" node test_lifecycle.js

# 3. Run Newman API collection against the public URL
npx newman run docs/postman/TraceIt_API_Collection.json \
  --environment docs/postman/TraceIt_Local_Environment.json \
  --env-var "baseUrl=$APP_URL"
```

### Inspect Eureka via SSH Tunnel (Private Only)

```bash
ssh -i ~/.ssh/id_ed25519 -N -L 8761:localhost:8761 ubuntu@$(terraform output -raw public_ip)
# Or forward from the Docker container network if needed:
# ssh -i ~/.ssh/id_ed25519 ubuntu@$(terraform output -raw public_ip) \
#   "docker compose -f /opt/traceit/traceit-logistics/docker-compose.prod.yml exec -T eureka-server wget -qO- http://localhost:8761/eureka/apps"
```

---

## 🔍 Viewing Logs

```bash
# Bootstrap / cloud-init log
ssh -i ~/.ssh/id_ed25519 ubuntu@$(terraform output -raw public_ip) "sudo tail -n 100 -f /var/log/traceit-bootstrap.log"

# Docker Compose service logs
ssh -i ~/.ssh/id_ed25519 ubuntu@$(terraform output -raw public_ip) \
  "cd /opt/traceit/traceit-logistics && docker compose -f docker-compose.prod.yml logs -f --tail=50"
```

---

## 💰 Estimated Cost & Teardown

- **EC2 `m7i-flex.large`** (`eu-north-1`): ~\$0.08–\$0.10/hour (~\$60–\$75/month if left running 24/7)
- **EBS `gp3` (30 GB)** + **Elastic IP** (while attached): ~\$2.50/month
- **SSM Parameter Store** (Standard tier): Free

To avoid ongoing charges when done:

```bash
cd infra/terraform
terraform destroy
```

---

## 🛠️ Troubleshooting

| Symptom | Likely Cause | Fix |
| :--- | :--- | :--- |
| **Out of Memory (OOM) / container killed (`Exit 137`)** | JVM heap limits exceeded host RAM | Check `docker stats`; verify `JAVA_TOOL_OPTIONS` in `docker-compose.prod.yml` fits within 8 GiB RAM, or add swap (`fallocate -l 2G /swapfile`). |
| **Bootstrap failed or app unreachable after 5 min** | Docker build error, Git clone failure, or SSM IAM issue | SSH in and inspect `/var/log/traceit-bootstrap.log` and `/var/log/cloud-init-output.log`. Confirm `/opt/traceit/.env` exists (`ls -l /opt/traceit/.env`). |
| **SSH timeout or connection refused** | Your public IP changed or `ssh_allowed_cidr` is wrong | Update `ssh_allowed_cidr` in `terraform.tfvars` and re-run `terraform apply`. |
| **HTTP 502 Bad Gateway from Nginx** | `api-gateway` is still starting or failed healthcheck | Check `docker compose -f docker-compose.prod.yml ps` and `docker compose -f docker-compose.prod.yml logs api-gateway`. |
