# TraceIt Logistics — Service-Oriented Microservices Platform

TraceIt Logistics is a high-availability, Service-Oriented Architecture (SOA) platform for real-time logistics shipment tracking and courier telemetry management. It coordinates multi-stage package lifecycles, route tracking, courier dispatching, and customer notifications across independent, resilient microservices.

---

## 🏛️ System Architecture & Services

The platform follows a database-per-service pattern fronted by an intelligent API Gateway, with synchronous inter-service communication over Spring Cloud OpenFeign and Eureka Service Discovery.

```
                         +-----------------------------------+
                         |    React 19 + Vite Frontend       |
                         +-----------------+-----------------+
                                           | HTTPS / JWT
                                           v
                         +-----------------------------------+
                         |      API Gateway (Port 8080)      |
                         |  - Global JWT Validation Filter   |
                         |  - Client-side Load Balancing     |
                         |  - Rate Limiting (Token Bucket)   |
                         +--+--------+---------+----------+--+
                            |        |         |          |
            +---------------+        |         |          +---------------+
            v                        v         v                          v
    +---------------+    +---------------+ +---------------+      +---------------+
    |  Auth Service |    |Shipment Serv. | |Tracking Serv. |      | Notification  |
    |  (Port 8081)  |    |  (Port 8082)  | |  (Port 8083)  |      |  (Port 8084)  |
    |  [auth_db]    |    | [shipment_db] | | [tracking_db] |      |[notification_db|
    +---------------+    +-------+-------+ +-------+-------+      +-------+-------+
                                 |  OpenFeign      |  OpenFeign           ^
                                 +---------------->+----------------------+
                                  (Init Tracking)    (Status/Location Alert)
```

For detailed architectural specifications and design diagrams:
- 📖 [Architecture & Requirements Specification](docs/REQUIREMENTS.md)
- 📊 [Mermaid Architecture & Sequence Diagrams](docs/DIAGRAMS.md)
- ⚙️ [Developer Execution & Run Guide](docs/RUN_GUIDE.md)
- ☁️ [AWS Cloud Deployment Guide (Docker + Terraform)](docs/DEPLOYMENT.md)

---

## 🛠️ Technology Stack

- **Backend Microservices:** Java 25 / 17, Spring Boot 3.4.x, Spring Cloud 2024.x (Netflix Eureka, Spring Cloud Gateway, OpenFeign, LoadBalancer, Resilience4j Circuit Breaker)
- **Security:** Spring Security 6, JWT (HS256) with role-based access control (`ROLE_CUSTOMER`, `ROLE_COURIER`, `ROLE_ADMIN`)
- **Database & Persistence:** PostgreSQL 17 (Database-per-service with independent schemas: `auth_db`, `shipment_db`, `tracking_db`, `notification_db`), Spring Data JPA / Hibernate
- **Frontend Dashboard:** React 19, Vite, Leaflet OpenStreetMap, Tailwind CSS, Lucide Icons, Axios
- **Containerization & Orchestration:** Docker & Docker Compose

---

## 🚀 How to Run the Platform

### Option 1: Full Stack via Docker Compose (Recommended)
```bash
# 1. Create .env from template
cp .env.example .env

# 2. Build and start all backend services & database
docker compose up --build -d

# 3. Start Frontend Dashboard
cd frontend
npm install
npm run dev
```
- Frontend UI: `http://localhost:5173`
- API Gateway: `http://localhost:8080`
- Eureka Discovery Dashboard: `http://localhost:8761`

### Option 2: Running via IDE (VS Code / Spring Tool Suite)
For step-by-step local execution instructions and launch configurations, consult the [Run Guide](docs/RUN_GUIDE.md).

---

## 🧪 Seeding Demo Data

To populate sample users, active route shipments, waybills, and notification histories for live evaluation:
```bash
node scripts/seed_demo_data.js
```

---

## 🚦 Automated Headless API Testing (Postman & Newman)

To run the complete automated API regression test suite against the running stack using Newman:
```bash
npx newman run docs/postman/TraceIt_API_Collection.json --environment docs/postman/TraceIt_Local_Environment.json
```

---

## ⚡ End-to-End Lifecycle & Verification Scripts

To execute the automated end-to-end integration and lifecycle verification suites:
```bash
node test_e2e.js
node test_lifecycle.js
```

---

## ⚖️ Load Balancing Verification (Scaling `tracking-service`)

To verify client-side load balancing across multiple `tracking-service` instances via the API Gateway (`lb://TRACKING-SERVICE`):

```powershell
# 1. Scale tracking-service to 2 instances (wait ~20s for Eureka registration)
docker compose up -d --scale tracking-service=2

# 2. Authenticate and send 10 requests through the API Gateway, inspecting X-Served-By
$login = Invoke-RestMethod -Uri http://localhost:8080/api/auth/login -Method Post -ContentType "application/json" -Body '{"username":"priya_customer","password":"PriyaDemo@2026"}'
1..10 | ForEach-Object {
    $res = Invoke-WebRequest -Uri http://localhost:8080/api/tracking/SWIFT-B91D65F4 -Headers @{Authorization="Bearer $($login.token)"} -UseBasicParsing
    "Request $_ -> X-Served-By: $($res.Headers['X-Served-By'])"
}
```

---

## ☁️ AWS Cloud Deployment (Docker + Terraform)

A production single-EC2 deployment (`Ubuntu 24.04 LTS`, `m7i-flex.large`, Elastic IP, SSM `SecureString` secrets, Nginx reverse proxy on port `80`) is defined in [infra/terraform](infra/terraform/README.md).

```bash
cd infra/terraform
cp terraform.tfvars.example terraform.tfvars
# Set ssh_allowed_cidr = "<YOUR_PUBLIC_IP>/32"

terraform init
terraform validate
terraform plan -out=tfplan
terraform apply tfplan
```

See the full [AWS Cloud Deployment Guide](docs/DEPLOYMENT.md) for architecture diagrams, verification scripts (`BASE_URL` support), log inspection, and teardown instructions.

