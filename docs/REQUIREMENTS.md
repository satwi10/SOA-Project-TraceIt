# TraceIt Logistics — Software Requirements Specification (SRS)

**System Name:** TraceIt Logistics — Real-Time Telemetry & Courier Tracking Platform  
**Architecture Style:** Service-Oriented Architecture (SOA) / Database-per-Service Microservices  
**Discovery & Routing:** Netflix Eureka Service Registry & Spring Cloud Gateway  
**Document Version:** 2.0 (Rubric-Aligned Architecture Specification)

---

## 1. Problem Definition & Context

Modern freight and parcel logistics operations face significant challenges in end-to-end operational visibility, data consistency, and real-time shipment monitoring. Legacy monolithic dispatch architectures suffer from:
1. **Single Points of Failure (SPOF)**: A failure in notification dispatch or high-frequency polling can degrade or crash core booking and inventory operations.
2. **Coupled Data Models**: Shared monolithic databases prevent independent scaling of high-throughput telemetry writes vs low-frequency customer profile operations.
3. **Security & Role Bleed**: Lack of centralized edge validation allows unauthorized internal privilege escalation or identity spoofing across services.
4. **Lack of Resilient Fallbacks**: Network interruptions between order booking and tracking systems frequently result in corrupted, half-initialized shipment states.

**TraceIt Logistics** addresses these challenges by implementing an autonomous, resilient Service-Oriented Architecture (SOA) where discrete business capabilities (Identity, Booking, Telemetry, Notifications) operate as independent microservices behind a unified API Gateway with centralized authentication, distributed rate limiting, and circuit breaker boundaries.

---

## 2. Stakeholders & System Actors

### 2.1. Stakeholders
- **Logistics Enterprise Management**: Requires reliable, fault-isolated infrastructure that scales independently during peak shipping seasons.
- **Operations & Fleet Dispatchers**: Requires accurate, chronological waypoint history and real-time vehicle geolocation feeds.
- **End Customers (Consignees & Shippers)**: Requires sub-second tracking lookups, route visualization on an interactive map, and timely status change notifications.
- **Compliance & Security Auditors**: Requires full traceability via unique correlation IDs, immutable audit logs, and strict role-based access control.

### 2.2. System Actors
- **Customer (`ROLE_CUSTOMER` / `ROLE_USER`)**: Authenticated user who books shipment consignments, reviews order history, views live tracking telemetry on the interactive map, and audits delivery notifications.
- **Courier (`ROLE_COURIER`)**: Field delivery operator authorized to capture GPS coordinates via the interactive map and inject live waypoint status updates (`IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`).
- **Administrator (`ROLE_ADMIN`)**: Operations supervisor with full visibility across shipment records, system registry instances, and telemetry breadcrumbs.
- **Automated Telemetry Simulator (`LocationSimulator`)**: Optional test simulator component (present in codebase but disabled by default via `tracking.scheduler.enabled=false`). In standard operations, all waypoint updates are exclusively courier-driven.

---

## 3. Functional Requirements (FR)

| Requirement ID | Requirement Name | Microservice Owner | Target Endpoint & Method | Input Payload / Parameters | Processing Logic & Security Boundaries | Output / Response |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **FR-01** | **User Registration** | `auth-service` | `POST /api/auth/register` | `username`, `email`, `password`, `role` | Validates email/username uniqueness, encodes password using BCrypt (10 rounds), persists user entity to `auth_db.users`. | `201 Created` / `400 Bad Request` |
| **FR-02** | **User Login & JWT Issuance** | `auth-service` | `POST /api/auth/login` | `username`, `password` | Verifies BCrypt hash. Generates signed HMAC-SHA256 JWT containing `userId`, `username`, `role`, issuedAt, and 1-hour expiration. | `200 OK` with `{ token, username, role, userId }` |
| **FR-03** | **Gateway JWT Edge Filter** | `api-gateway` | Global Pre-Filter on `/**` | `Authorization: Bearer <JWT>` | Whitelists `/api/auth/**`, `/actuator/**`. For protected routes: validates HMAC-SHA256 signature and `exp`. Injects `X-User-Id` and `X-Role` headers downstream. | Passes to downstream or returns `401 Unauthorized` |
| **FR-04** | **Service Discovery Registration** | `eureka-server` | `:8761/eureka/apps` | Instance metadata, heartbeats | Microservices register on startup, send heartbeats every 30s, and de-register on shutdown. Monitored via Spring Boot Actuator. | Service instance map for `lb://` resolution |
| **FR-05** | **Shipment Booking** | `shipment-service` | `POST /api/shipments` | `pickupAddress`, `deliveryAddress`, `packageDetails` | Authenticated customer binds booking. Generates unique waybill `SWIFT-XXXXXXXX`. Persists to `shipment_db`. Calls `tracking-service` via OpenFeign. | `201 Created` with full shipment entity & tracking code |
| **FR-06** | **Customer Shipment History** | `shipment-service` | `GET /api/shipments/my-shipments` | `X-User-Id` (from Gateway) | Queries `shipment_db.shipments` filtered by `customer_id`. Returns all consignments booked by the authenticated user. | `200 OK` with JSON array of shipment summaries |
| **FR-07** | **Tracking Initialization** | `tracking-service` | `POST /api/tracking/init` | `shipmentId`, `trackingNumber`, `customerId` | Initializes tracking record with `status=BOOKED`. Records initial entry in `tracking_history` table. | `200 OK` with initialized tracking payload |
| **FR-08** | **Courier Telemetry Injection** | `tracking-service` | `PATCH /api/tracking/{tn}/update` | `status`, `checkpointName`, `latitude`, `longitude` | Gateway enforces `ROLE_COURIER` / `ROLE_ADMIN` (`403` on breach). Updates current status/coords in `tracking_db.tracking`, appends entry to `tracking_history`, triggers Feign call to `notification-service`. | `200 OK` with updated tracking payload |
| **FR-09** | **Live Telemetry & Checkpoint Query** | `tracking-service` | `GET /api/tracking/{tn}` | `trackingNumber` path variable | Retrieves live location, current status, active checkpoint, and complete chronological breadcrumbs from `tracking_history`. | `200 OK` with tracking object + history array |
| **FR-10** | **Automated Location Simulator (Optional / Disabled by Default)** | `tracking-service` | Internal `@Scheduled` (conditional on `tracking.scheduler.enabled=true`) | Active, non-delivered shipments | Background simulation engine (disabled by default via `tracking.scheduler.enabled=false`). When enabled, steps active shipments through sequential coordinates. In standard operation, telemetry is courier-driven. | Updates database & dispatches milestone notifications when enabled |
| **FR-11** | **Notification Ingestion & Dispatch** | `notification-service` | `POST /api/notifications` | `shipmentId`, `customerId`, `status`, `checkpointName` | Composes customer alert string, records delivery channel (`EMAIL`/`SMS`), persists record with status `SENT` in `notification_db`. | `200 OK` with notification record |
| **FR-12** | **Customer Notification Audit** | `notification-service` | `GET /api/notifications/my-notifications` | `X-User-Id` (from Gateway) | Queries `notification_db.notifications` for all delivery and waypoint alerts dispatched to the authenticated customer. | `200 OK` with list of notification alerts |

---

## 4. Non-Functional Requirements (NFR)

### 4.1. Security Requirements (SEC)
- **NFR-SEC-01 (Stateless Edge Verification)**: All protected microservice endpoints must verify identity at the `api-gateway` edge using signed HMAC-SHA256 JWT tokens. No session state is retained in server memory.
- **NFR-SEC-02 (Token Expiration & Revocation Horizon)**: JWT tokens must enforce a strict 1-hour expiration lifespan ($3,600,000\text{ ms}$). Expired tokens must be rejected at the gateway with `401 Unauthorized` and an explicit expired session message.
- **NFR-SEC-03 (Role-Based Access Control - RBAC)**: Strict role segregation must distinguish `ROLE_CUSTOMER`, `ROLE_COURIER`, and `ROLE_ADMIN`. Calls to courier-only telemetry endpoints (`PATCH /api/tracking/**/update`) by standard customers must return `403 Forbidden`.
- **NFR-SEC-04 (Header Spoofing Prevention)**: The API Gateway strips and overwrites any incoming client-supplied `X-User-Id` or `X-Role` headers with trusted claims extracted directly from the verified JWT token.
- **NFR-SEC-05 (Credential Protection)**: Passwords must never be stored in plaintext and must be hashed with BCrypt (minimum 10 salt rounds). Passwords must never be returned in API response DTOs.

### 4.2. Performance Requirements (PERF)
- **NFR-PERF-01 (Tracking Telemetry Latency - Design Target)**: Design Target: $P_{95} \le 50\text{ ms}$; $P_{99} \le 100\text{ ms}$ for `GET /api/tracking/{trackingNumber}` under nominal load.
- **NFR-PERF-02 (Indexed Single-Query Retrieval)**: Telemetry lookups must resolve via unique B-Tree index on `tracking_number` with zero cross-database table joins.
- **NFR-PERF-03 (Polling Efficiency)**: Customer frontend client polls telemetry every 5 seconds, stopping immediately when status reaches `DELIVERED` to preserve network and database capacity.

### 4.3. Scalability Requirements (SCAL)
- **NFR-SCAL-01 (Horizontal Microservice Replication)**: All backend microservices (`auth`, `shipment`, `tracking`, `notification`) must be strictly stateless, allowing horizontal container replication behind Spring Cloud LoadBalancer (`lb://SERVICE-NAME`).
- **NFR-SCAL-02 (Token-Bucket Rate Limiting)**: High-frequency tracking endpoints (`GET /api/tracking/**`) must be protected by an in-memory token-bucket filter (`TrackingRateLimiterGatewayFilterFactory`) configured at 15 req/s with a burst capacity of 25 req/s per client IP, rejecting breaches with `429 Too Many Requests`.

### 4.4. Availability Requirements (AVAIL)
- **NFR-AVAIL-01 (Service Uptime Target)**: System must maintain $\ge 99.9\%$ operational availability.
- **NFR-AVAIL-02 (Dynamic Discovery & Eviction)**: Netflix Eureka must monitor instance heartbeats (30s interval) and automatically evict terminated instances. Spring Cloud LoadBalancer must redirect traffic to surviving instances without dropping client requests.
- **NFR-AVAIL-03 (Health-Aware Routing)**: All microservices must expose Spring Boot Actuator `/actuator/health` probes wired to Eureka via `eureka.client.healthcheck.enabled=true`.

### 4.5. Resilience & Fault-Tolerance Requirements (RESIL)
- **NFR-RESIL-01 (Defensive Inter-Service Boundaries)**: Synchronous OpenFeign inter-service calls (`Shipment` $\rightarrow$ `Tracking` and `Tracking` $\rightarrow$ `Notification`) must execute inside try-catch defensive boundaries with fallback logic.
- **NFR-RESIL-02 (Non-Cascading Outages)**: A total failure or downtime in `notification-service` must not abort or roll back a courier location update in `tracking-service`. A downtime in `tracking-service` must not prevent `shipment-service` from persisting the initial booking.
- **NFR-RESIL-03 (Gateway 503 Fallback)**: Gateway routing to unresolvable or crashed downstream services must return structured `503 Service Unavailable` JSON responses rather than hanging TCP connections.

---

## 5. Business Rules (BR)

- **BR-01 (Unique Waybill Identifier)**: Every shipment is assigned an immutable, unique waybill code formatted as `SWIFT-XXXXXXXX` (8 uppercase alphanumeric characters) upon creation.
- **BR-02 (Finality of Delivered Status)**: Once a shipment's status transitions to `DELIVERED`, no further status or location updates are permitted. Subsequent `PATCH` attempts must be rejected with `409 Conflict`.
- **BR-03 (Authorized Waypoint Telemetry)**: Only authenticated users with `ROLE_COURIER` or `ROLE_ADMIN` are permitted to submit manual GPS waypoint telemetry updates.
- **BR-04 (Append-Only Historical Breadcrumbs)**: Checkpoint entries in `tracking_history` are strictly append-only and immutable to preserve a tamper-proof audit trail.
- **BR-05 (Customer Data Isolation)**: Customers can only query shipment history (`/api/shipments/my-shipments`) and notification logs (`/api/notifications/my-notifications`) belonging to their authenticated `userId`.

---

## 6. Detailed Use Cases

### Use Case UC-01: User Registration & Authentication
- **Primary Actor**: Customer / Courier / Admin
- **Preconditions**: User has network access to the application.
- **Trigger**: User fills registration/login form or issues HTTP request.
- **Main Flow**:
  1. Actor submits username, email, password, and desired role to `POST /api/auth/register`.
  2. `auth-service` validates uniqueness, hashes password with BCrypt, and persists user.
  3. Actor submits credentials to `POST /api/auth/login`.
  4. `auth-service` verifies BCrypt hash, creates HMAC-SHA256 JWT, and returns token and role.
- **Postconditions**: Actor receives valid JWT token stored client-side for subsequent authenticated API requests.

### Use Case UC-02: Shipment Consignment Booking
- **Primary Actor**: Customer (`ROLE_CUSTOMER`)
- **Preconditions**: Customer is authenticated with a valid JWT token.
- **Trigger**: Customer submits booking form with pickup, delivery, and package details.
- **Main Flow**:
  1. Request arrives at `api-gateway` with `Bearer <JWT>`.
  2. Gateway validates signature/expiry and injects `X-User-Id` and `X-Role: ROLE_CUSTOMER`.
  3. `shipment-service` creates shipment record (`status=BOOKED`, waybill `SWIFT-XXXXXXXX`).
  4. `shipment-service` calls `tracking-service` via OpenFeign `POST /api/tracking/init`.
  5. `tracking-service` creates tracking entity and inserts initial checkpoint in `tracking_history`.
  6. Customer receives `201 Created` response with waybill identifier.
- **Alternative Flow (Tracking Service Offline)**:
  - 4a. Feign call to `tracking-service` fails (connection refused).
  - 4b. `shipment-service` catches exception, logs warning, and commits shipment in `shipment_db`.
  - 4c. Customer receives `201 Created` with notice that tracking will initialize upon service recovery.
- **Postconditions**: Shipment record exists in database; tracking record is initialized.

### Use Case UC-03: Courier Waypoint Geolocation Dispatch
- **Primary Actor**: Courier (`ROLE_COURIER`)
- **Preconditions**: Courier is authenticated with `ROLE_COURIER` and has loaded an active waybill.
- **Trigger**: Courier drags pin or clicks on interactive Leaflet map and clicks "Transmit Telemetry Update".
- **Main Flow**:
  1. Courier selects checkpoint name, status code, and clicks location on the map.
  2. Frontend populates hidden `latitude` and `longitude` fields and submits `PATCH /api/tracking/{tn}/update`.
  3. Gateway validates JWT, verifies `ROLE_COURIER`, and proxies request to `tracking-service`.
  4. `tracking-service` verifies shipment is not already `DELIVERED`.
  5. `tracking-service` updates active coordinates in `tracking` table and appends row to `tracking_history`.
  6. `tracking-service` calls `notification-service` via Feign to compose and record alert.
  7. Courier interface displays success confirmation and updated waypoint audit trail.
- **Alternative Flow (Non-Courier User Attempts Update)**:
  - 3a. Gateway detects `X-Role` is `ROLE_CUSTOMER`.
  - 3b. Gateway immediately rejects request with `403 Forbidden`. No downstream call is made.
- **Alternative Flow (Shipment Already Delivered)**:
  - 4a. `tracking-service` detects `current_status == 'DELIVERED'`.
  - 4b. Returns `409 Conflict: Shipment is already DELIVERED`.
- **Postconditions**: Shipment location updated in database; historical breadcrumb logged; notification sent.

### Use Case UC-04: Customer Live Telemetry Tracking
- **Primary Actor**: Customer (`ROLE_CUSTOMER` / `ROLE_USER` with Valid JWT)
- **Preconditions**: Valid waybill tracking number exists in tracking registry and customer possesses a valid authentication token.
- **Trigger**: Customer enters tracking number on the Track Shipment page.
- **Main Flow**:
  1. Frontend issues `GET /api/tracking/{trackingNumber}` to `api-gateway`.
  2. Gateway checks token-bucket rate limiter (15 req/s, Burst 25).
  3. Request routes to `tracking-service`, which queries `tracking` and `tracking_history`.
  4. Frontend receives live status, coordinates, active checkpoint, and chronological history.
  5. Interactive Leaflet map renders active vehicle marker with radar pulse and route polyline connecting all historical waypoints.
  6. Polling timer refreshes telemetry every 5 seconds, smoothly panning map on coordinate updates.
- **Alternative Flow (Rate Limit Exceeded)**:
  - 2a. Client exceeds 25 requests in burst window.
  - 2b. Gateway returns `429 Too Many Requests`. Frontend delays polling interval.
- **Postconditions**: Customer visualizes accurate live telemetry and chronological route path.

---

## 7. System Constraints & Assumptions

1. **Stateless HTTP REST over WebSockets**: The client uses periodic HTTP polling (5s interval) rather than bidirectional WebSockets, simplifying load balancing, caching, and horizontal scaling.
2. **Database-per-Service Isolation**: Each microservice maintains a distinct, isolated MySQL schema (`auth_db`, `shipment_db`, `tracking_db`, `notification_db`). Cross-database SQL joins and foreign keys between schemas are strictly prohibited.
3. **Synchronous OpenFeign with Resilience Boundaries**: Service-to-service communication is synchronous REST via Spring Cloud OpenFeign wrapped in try-catch resilience boundaries, avoiding the operational overhead of message broker clusters.
4. **Actuator Health-Driven Discovery**: Microservice liveness and database connectivity are monitored via Spring Boot Actuator `/actuator/health` and synchronized with Eureka instance registration.
5. **Tile Server Dependency**: Interactive maps utilize free, public OpenStreetMap tile servers (`https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png`) requiring standard outbound HTTP access without API key management.
