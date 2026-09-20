# TraceIt Logistics — Developer Run & Execution Guide (VS Code & STS)

This document provides complete instructions for configuring, running, and debugging the entire **TraceIt Logistics** microservices suite across **Visual Studio Code** and **Spring Tool Suite (STS / Eclipse)** using **PostgreSQL 17**.

---

## 🏗️ Architecture & Port Map

| Component | Port | Technology | Database / Schema | Health Endpoint |
| :--- | :--- | :--- | :--- | :--- |
| **API Gateway** | `8080` | Spring Cloud Gateway (WebFlux) | &mdash; | `http://localhost:8080/actuator/health` |
| **Auth Service** | `8081` | Spring Boot (MVC, JPA, JWT) | `auth_db` | `http://localhost:8081/actuator/health` |
| **Shipment Service** | `8082` | Spring Boot (MVC, JPA, Feign) | `shipment_db` | `http://localhost:8082/actuator/health` |
| **Tracking Service** | `8083` | Spring Boot (MVC, JPA, Feign) | `tracking_db` | `http://localhost:8083/actuator/health` |
| **Notification Service** | `8084` | Spring Boot (MVC, JPA) | `notification_db` | `http://localhost:8084/actuator/health` |
| **Eureka Server** | `8761` | Spring Cloud Netflix Eureka | &mdash; | `http://localhost:8761/` |
| **PostgreSQL Database** | `5432` | PostgreSQL 17 / 16 | `postgres` | Port `5432` |
| **Frontend Web App** | `5173` | React 19 + Vite | &mdash; | `http://localhost:5173` |

---

## ⚙️ Prerequisites

1. **Java JDK 25** installed and configured on your `PATH` (`java -version`).
2. **Node.js (v18+) & npm** (`node -v`, `npm -v`).
3. **Maven 3.9+** or Maven wrapper (`mvn -v`).
4. **PostgreSQL 17** running on port `5432`:
   - Default user: `postgres`
   - Default development password: `your_postgres_password` (or set environment variable `DB_PASSWORD=123456`)

### 1-Click Database Provisioning (Local PostgreSQL):
Run this command in PowerShell to ensure all 4 microservice schemas exist:
```powershell
$env:PGPASSWORD='your_postgres_password'
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -h localhost -p 5432 -c "CREATE DATABASE auth_db; CREATE DATABASE shipment_db; CREATE DATABASE tracking_db; CREATE DATABASE notification_db;"
```
*(If running database via Docker: `docker compose up -d postgres` creates them automatically from `docker/postgres/init.sql`).*

---

## 🅰️ Option 1: Running in Visual Studio Code

### 1. Recommended VS Code Extensions:
- **Extension Pack for Java** (`vscjava.vscode-java-pack`)
- **Spring Boot Extension Pack** (`vmware.vscode-spring-boot`)
- **Spring Initializr Java Support** (`vscjava.vscode-spring-initializr`)

### 2. Multi-Service VS Code Launch Configuration
Open `D:\SOA PROJECT-13\traceit-logistics\.vscode\launch.json` and configure:

```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "type": "java",
      "name": "1. Eureka Server",
      "request": "launch",
      "mainClass": "com.traceit.eureka_server.EurekaServerApplication",
      "projectName": "eureka-server"
    },
    {
      "type": "java",
      "name": "2. Auth Service",
      "request": "launch",
      "mainClass": "com.traceit.auth_service.AuthServiceApplication",
      "projectName": "auth-service",
      "env": {
        "JWT_SECRET": "${env:JWT_SECRET}",
        "DB_PASSWORD": "${env:DB_PASSWORD}"
      }
    },
    {
      "type": "java",
      "name": "3. Shipment Service",
      "request": "launch",
      "mainClass": "com.traceit.shipment_service.ShipmentServiceApplication",
      "projectName": "shipment-service",
      "env": {
        "DB_PASSWORD": "${env:DB_PASSWORD}"
      }
    },
    {
      "type": "java",
      "name": "4. Tracking Service",
      "request": "launch",
      "mainClass": "com.traceit.tracking_service.TrackingServiceApplication",
      "projectName": "tracking-service",
      "env": {
        "DB_PASSWORD": "${env:DB_PASSWORD}"
      }
    },
    {
      "type": "java",
      "name": "5. Notification Service",
      "request": "launch",
      "mainClass": "com.traceit.notification_service.NotificationServiceApplication",
      "projectName": "notification-service",
      "env": {
        "DB_PASSWORD": "${env:DB_PASSWORD}"
      }
    },
    {
      "type": "java",
      "name": "6. API Gateway",
      "request": "launch",
      "mainClass": "com.traceit.api_gateway.ApiGatewayApplication",
      "projectName": "api-gateway",
      "env": {
        "JWT_SECRET": "${env:JWT_SECRET}"
      }
    }
  ]
}
```

### 3. Execution Sequence:
1. Open the **Run & Debug panel** (`Ctrl + Shift + D`).
2. Start **`1. Eureka Server`** &rarr; Wait until console outputs `Started EurekaServerApplication` on port `8761`.
3. Start **`2. Auth Service`**, **`3. Shipment Service`**, **`4. Tracking Service`**, and **`5. Notification Service`**.
4. Start **`6. API Gateway`**.
5. Check Eureka Dashboard at **`http://localhost:8761`** &mdash; confirm all 5 clients report **UP**.

---

## 🅱️ Option 2: Running in Spring Tool Suite 4 (STS / Eclipse)

### 1. Import Projects:
1. Launch **Spring Tool Suite 4**.
2. Click **File > Import... > Maven > Existing Maven Projects**.
3. In **Root Directory**, browse to the repository root directory.
4. Check all 6 Maven projects:
   - `eureka-server`
   - `api-gateway`
   - `auth-service`
   - `shipment-service`
   - `tracking-service`
   - `notification-service`
5. Click **Finish**.

### 2. Environment Variables Configuration:
For each service in **Run Configurations** (`Run > Run Configurations... > Spring Boot App`):
- **`auth-service`**:
  - Tab **Environment** &rarr; Click **Add...**:
    - `JWT_SECRET`: `${JWT_SECRET}` *(or your 256-bit key)*
    - `DB_PASSWORD`: `${DB_PASSWORD}` *(your local PostgreSQL password)*
- **`api-gateway`**:
  - Tab **Environment** &rarr; `JWT_SECRET`: `${JWT_SECRET}`
- **`shipment-service` / `tracking-service` / `notification-service`**:
  - Tab **Environment** &rarr; `DB_PASSWORD`: `${DB_PASSWORD}`

### 3. Launch via Spring Boot Dashboard:
1. Open the **Spring Boot Dashboard** tab in STS.
2. Start `eureka-server` first.
3. Select and start all remaining services (`auth-service`, `shipment-service`, `tracking-service`, `notification-service`, `api-gateway`).

---

## 📦 Option 3: Running the Entire Backend in Docker Compose

If you do not wish to run individual Spring Boot processes manually, run the complete production-grade containerized stack:

```powershell
cd "D:\SOA PROJECT-13\traceit-logistics"
docker compose up --build -d
```
To stop the stack:
```powershell
docker compose down
```

---

## 🌐 Running the Frontend Application

1. Open a terminal in `D:\SOA PROJECT-13\traceit-logistics\frontend`:
```powershell
cd "D:\SOA PROJECT-13\traceit-logistics\frontend"
npm install
npm run dev
```
2. Open your browser and navigate to: **`http://localhost:5173`**

---

## 🎯 Seeding Repeatable Review Demo Data

To populate the databases with realistic demo users, active in-transit shipments, delivered conflict tests, and notification streams:

```powershell
cd "D:\SOA PROJECT-13\traceit-logistics"
node scripts/seed_demo_data.js
```

#### 🔐 Demo User Accounts:
> [!NOTE]
> Demo user credentials are generated dynamically upon running `scripts/seed_demo_data.js`. See the seed script execution console output for current demo credentials and tokens.

| Role | Username | Password | Purpose |
| :--- | :--- | :--- | :--- |
| **CUSTOMER** | `priya_customer` | *(See seed script output)* | Shipment booking, notification inbox |
| **CUSTOMER** | `arjun_customer` | *(See seed script output)* | Shipment booking, notification inbox |
| **COURIER** | `ravi_courier` | *(See seed script output)* | Live GPS telemetry & interactive map updates |
| **ADMIN** | `admin` | *(Configured via `ADMIN_PASSWORD` env)* | System administrator |

#### 📦 Demo Scenarios & Waybills:
| Scenario | Tracking Waybill | Status | Demo Talking Point |
| :--- | :--- | :--- | :--- |
| **1. Fresh Booking** | `SWIFT-03FFA329` | `BOOKED` | Demonstrates brand new shipment with 1 initial checkpoint. |
| **2. Active In-Transit** | `SWIFT-11392D4D` | `IN_TRANSIT` | Demonstrates live route history progression across checkpoints. |
| **3. Last-Mile Delivery** | `SWIFT-30E79338` | `OUT_FOR_DELIVERY` | Demonstrates out-for-delivery status & van dispatch alerts. |
| **4. Delivered (Guard)**| `SWIFT-551D7E4C` | `DELIVERED` | Demonstrates 409 Conflict Guard against updating completed deliveries. |
| **5. Live Review Action**| `SWIFT-FB2FAEAC` | `BOOKED` | **Ready for live review**: Paste into Courier Console during demo to show live update! |

---

## 🔍 Troubleshooting & Common Fixes

### 1. Port Conflict (`Port 8081/8082/... already in use`):
Find and terminate existing processes occupying the ports:
```powershell
Get-NetTCPConnection -LocalPort 8080,8081,8082,8083,8084,8761 -ErrorAction SilentlyContinue | Select-Object LocalPort, OwningProcess
Stop-Process -Id <PID> -Force
```

### 2. Service Discovery Delay (`503 Service Unavailable` on Gateway):
Eureka client heartbeat and gateway routing table take 10–15 seconds on fresh startup to populate. Verify registration on `http://localhost:8761`.

### 3. Database Connection Failure:
Confirm PostgreSQL 17 service is running:
```powershell
Get-Service -Name *postgres*
```
And verify credentials by testing a query:
```powershell
$env:PGPASSWORD='your_postgres_password'
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -h localhost -p 5432 -c "SELECT version();"
```
