# PS013 — Real-Time Logistics Telemetry & Courier Tracking Platform
## TraceIt Logistics — SOA Architecture Analysis

---

## 1. Complete System Architecture

**Design pattern:** Database-per-service microservices, fronted by a single API Gateway, with synchronous REST for client traffic and synchronous REST (via OpenFeign) for the fixed internal call chain. All services register with Eureka for discovery, and both the Gateway and Feign clients use client-side load balancing.

```
                              +------------------+
                              |     Client       |
                              |  (Web / Mobile)  |
                              +--------+---------+
                                       |  HTTPS + JWT
                                       v
                        +--------------------------------+
                        |         API Gateway :8080       |
                        |  - JWT validation filter         |
                        |  - Path-based routing             |
                        |  - Client-side load balancing     |
                        |    (lb://SERVICE-NAME)            |
                        +----+--------+--------+-----------+
                             |        |        |         |
                 +-----------+   +----+---+  +-+------+ +--+----------+
                 |               |        |  |        | |             |
                 v               v        v  v        v v             v
        +----------------+ +-----------+ +------------+ +----------------+
        |  Auth Service  | | Shipment  | | Tracking   | | Notification   |
        |     :8081      | | Service   | | Service    | | Service        |
        |                | |  :8082    | |  :8083     | |  :8084         |
        | auth_db (MySQL)| | shipment_db| | tracking_db| | notification_db|
        +----------------+ +-----+-----+ +-----+------+ +-------+--------+
                                  |  Feign        |  Feign         ^
                                  +-------------->+----------------+
                                  (init tracking) (status/location alert)

                 All services (incl. Gateway) register & discover via:
                        +------------------------------+
                        |     Eureka Server :8761       |
                        |   (service registry + UI)     |
                        +------------------------------+
```

**Key architectural decisions**

| Concern | Choice | Why |
|---|---|---|
| Client → service traffic | Synchronous REST through API Gateway | Simple, matches specified tech stack, easy to demo |
| Service → service traffic | Synchronous REST via OpenFeign + Eureka | Matches the explicit "Shipment → Tracking → Notification" chain in the problem statement; no broker required by the tech list |
| Data ownership | One MySQL schema per service (database-per-service) | Core SOA/microservices principle — no service reaches into another's tables |
| Discovery | Netflix Eureka | Explicitly required |
| Load balancing | Spring Cloud LoadBalancer (client-side, Eureka-aware) | Explicitly required; works at Gateway level and Feign level |
| Security | Spring Security + JWT, enforced primarily at the Gateway | Explicitly required; single choke point is simplest for a college project |

---

## 2. Responsibilities of Each Microservice

**Eureka Server (`:8761`)**
- Pure registry — no business logic.
- Every other service registers itself on startup and sends heartbeats.
- Exposes a dashboard (`/`) showing registered instances — useful for your demo/viva.

**API Gateway (`:8080`)**
- Single entry point for all client traffic.
- Applies a global JWT filter to every route except public ones (`/api/auth/register`, `/api/auth/login`).
- Routes requests by path prefix to the correct service using logical names (`lb://SHIPMENT-SERVICE`, etc.), resolved via Eureka.
- Performs client-side load balancing across multiple instances of a service automatically.

**Auth Service (`:8081`)**
- User registration (hashes password with BCrypt, stores in `auth_db`).
- Login — validates credentials, issues a signed JWT (claims: `sub`, `userId`, `role`, `iat`, `exp`).
- Owns the `users` table exclusively.

**Shipment Service (`:8082`)**
- Handles shipment booking: validates request, generates a unique tracking number, persists the shipment (status `BOOKED`) in `shipment_db`.
- Immediately calls Tracking Service (Feign) to initialize a tracking record for the new shipment.
- Exposes read endpoints for a customer's shipment history.

**Tracking Service (`:8083`)**
- Owns the live state of a shipment: current location, current status, and a full checkpoint history.
- Accepts location/status updates (from a simulated courier feed or scheduler).
- On every meaningful update, calls Notification Service (Feign) to trigger a customer alert.
- Exposes the read endpoint customers poll for real-time status.

**Notification Service (`:8084`)**
- Receives alert requests from Tracking Service.
- Composes a message and "dispatches" it (console log / stored record; a real email integration is an easy stretch goal via `JavaMailSender`).
- Persists a notification history per shipment/customer for audit and for a "notification history" endpoint.

---

## 3. Database Design

Each service owns its own MySQL schema — no foreign keys *across* schemas, only logical references (IDs passed over the API).

**`auth_db.users`**
| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| username | VARCHAR, unique | |
| email | VARCHAR, unique | |
| password_hash | VARCHAR | BCrypt |
| role | VARCHAR | e.g. CUSTOMER, COURIER, ADMIN |
| created_at | TIMESTAMP | |

**`shipment_db.shipments`**
| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| tracking_number | VARCHAR, unique | generated at booking |
| customer_id | BIGINT | logical FK to `users.id` |
| pickup_address | VARCHAR | |
| delivery_address | VARCHAR | |
| package_details | VARCHAR | weight, type, etc. |
| status | ENUM | BOOKED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, CANCELLED |
| created_at / updated_at | TIMESTAMP | |

**`tracking_db.tracking`**
| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| shipment_id | BIGINT | logical FK to `shipments.id` |
| tracking_number | VARCHAR | denormalized for fast lookup |
| current_latitude / current_longitude | DECIMAL | |
| current_status | ENUM | mirrors shipment status |
| last_updated_at | TIMESTAMP | |

**`tracking_db.tracking_history`**
| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| tracking_id | BIGINT | FK within same schema |
| latitude / longitude | DECIMAL | |
| status | ENUM | |
| checkpoint_name | VARCHAR | e.g. "Hyderabad Hub" |
| recorded_at | TIMESTAMP | |

**`notification_db.notifications`**
| Column | Type | Notes |
|---|---|---|
| id | BIGINT PK | |
| shipment_id | BIGINT | logical FK |
| customer_id | BIGINT | logical FK |
| message | VARCHAR | |
| channel | ENUM | EMAIL, SMS, PUSH (simulated) |
| status | ENUM | SENT, FAILED |
| created_at | TIMESTAMP | |

---

## 4. Communication Flow

- **Client ↔ system:** synchronous REST/HTTPS, always through the Gateway, JWT in the `Authorization: Bearer <token>` header.
- **Service ↔ service:** synchronous REST via **Spring Cloud OpenFeign**, resolved through Eureka by logical service name (never a hardcoded host:port), automatically load-balanced.
- **Fixed chain:** `Shipment Service → Tracking Service` (on booking, to create the initial tracking record) and `Tracking Service → Notification Service` (on any status/location change).
- Every service, including the Gateway, is a Eureka client.

---

## 5. API Gateway Flow

1. All client requests hit `:8080` first — nothing bypasses the Gateway.
2. Route table (in `application.yml`) maps path prefixes to logical service names:
   - `/api/auth/**` → `AUTH-SERVICE`
   - `/api/shipments/**` → `SHIPMENT-SERVICE`
   - `/api/tracking/**` → `TRACKING-SERVICE`
   - `/api/notifications/**` → `NOTIFICATION-SERVICE`
3. A global filter runs on every request. Public paths (`/api/auth/login`, `/api/auth/register`) are whitelisted and skip the filter.
4. For everything else, the filter extracts the `Authorization` header, validates the JWT's signature and expiry, and rejects with `401 Unauthorized` if it's missing or invalid.
5. On success, the filter can inject trusted headers (`X-User-Id`, `X-Role`) extracted from the JWT claims, so downstream services don't need to re-parse the token.
6. Routes use `uri: lb://SERVICE-NAME` — the `lb://` scheme tells Spring Cloud Gateway to resolve the name through Eureka and load-balance across all healthy instances.

---

## 6. JWT Authentication Flow

1. User registers via `POST /api/auth/register` (public route) — password is BCrypt-hashed before storage.
2. User logs in via `POST /api/auth/login` (public route) — Auth Service verifies credentials.
3. Auth Service issues a JWT signed with a shared secret (HS256 is simplest for a college project), embedding `userId`, `username`, `role`, `iat`, `exp`.
4. Token is returned to the client, which stores it and attaches it as `Authorization: Bearer <token>` on every subsequent call.
5. The Gateway's JWT filter validates the token on every protected route before forwarding the request.
6. **Trust boundary decision:** for this scope, the Gateway is the single enforcement point, and downstream services trust it (they're not reachable directly from outside the internal network in the demo setup). If you want to show defense-in-depth, you can add a lightweight filter in each downstream service too, validating the same shared secret — mention this as an optional enhancement in your report; it's not required to meet the problem statement.

---

## 7. Eureka Service Discovery Flow

1. Eureka Server starts first and exposes its registry + dashboard at `:8761`.
2. Every other service is configured as a Eureka client (`spring.application.name` + `eureka.client.service-url.defaultZone`).
3. On startup, each instance registers itself (service name, host, port, health) and sends periodic heartbeats (default every 30s).
4. Consumers (Gateway routes, Feign clients) don't hold hardcoded addresses — they resolve a logical service name to the current list of healthy instances via Eureka's client-side cache.
5. If an instance stops sending heartbeats, Eureka eventually marks it `DOWN` and evicts it, so traffic stops being routed there.
6. This is what lets you scale a service horizontally (e.g., run two Tracking Service instances) without touching any other service's configuration.

---

## 8. Load Balancing Strategy

- Uses **Spring Cloud LoadBalancer** (the modern replacement for Netflix Ribbon), applied at two layers:
  1. **Gateway → services:** routes declared as `lb://SHIPMENT-SERVICE` etc.
  2. **Service → service (Feign):** a `@FeignClient(name = "TRACKING-SERVICE")` interface resolves through the same Eureka-backed load balancer.
- Default algorithm is round-robin across all healthy registered instances.
- **Recommended demo:** run two instances of Tracking Service on different ports (e.g. `8083` and `8093`) with the same `spring.application.name=TRACKING-SERVICE`. Fire several tracking requests through the Gateway and show them alternating between instances (via logs or a response field). This directly demonstrates the "handle multiple concurrent tracking requests" and "high availability" requirements from the problem statement.

---

## 9. Real-Time Tracking Approach

Since the specified tech stack doesn't include a push mechanism (WebSocket/Kafka), the practical approach for this scope is **near-real-time via polling**, backed by a simulated location feed:

1. Tracking Service runs a `@Scheduled` job that periodically advances each active shipment through a predefined list of checkpoints (e.g., every 15–30 seconds in the demo), updating `tracking` and inserting a row into `tracking_history`.
2. The client calls `GET /api/tracking/{trackingNumber}` (through the Gateway) at a short interval (e.g., every 5–10 seconds) to get the latest state.
3. This satisfies "continuously update shipment location" and "real-time visibility" without needing infrastructure outside your stated tech stack.

**Optional stretch goal:** replace polling with WebSocket/STOMP (Spring supports this natively) for true server push — worth mentioning in your report as a "future enhancement" even if you don't implement it.

---

## 10. Notification Flow

1. A location/status change is detected in Tracking Service (from the scheduler or a manual update endpoint).
2. Tracking Service persists the change, then synchronously calls Notification Service via Feign: `POST /api/notifications` with `{ shipmentId, customerId, status, message }`.
3. Notification Service composes the final message text, "sends" it (log line / simulated channel — real email via `JavaMailSender` is an easy add-on), and persists a `notifications` record.
4. Notification Service returns an acknowledgment to Tracking Service.
5. Optionally expose `GET /api/notifications/{customerId}` (through the Gateway) so a customer can view their alert history.

---

## 11. Recommended Project Structure

Treat each service as an independent Spring Boot Maven project (this mirrors real SOA deployments better than a single multi-module build, and is simpler to run/grade individually):

```
swiftdispatch-logistics/
├── eureka-server/
│   └── src/main/java/.../EurekaServerApplication.java
│
├── api-gateway/
│   └── src/main/java/.../
│       ├── ApiGatewayApplication.java
│       ├── filter/JwtAuthenticationFilter.java
│       └── config/RouteConfig.java (or application.yml routes)
│
├── auth-service/
│   └── src/main/java/.../
│       ├── controller/AuthController.java
│       ├── service/AuthService.java
│       ├── repository/UserRepository.java
│       ├── entity/User.java
│       └── security/JwtUtil.java
│
├── shipment-service/
│   └── src/main/java/.../
│       ├── controller/ShipmentController.java
│       ├── service/ShipmentService.java
│       ├── repository/ShipmentRepository.java
│       ├── entity/Shipment.java
│       └── client/TrackingClient.java   (Feign interface)
│
├── tracking-service/
│   └── src/main/java/.../
│       ├── controller/TrackingController.java
│       ├── service/TrackingService.java
│       ├── repository/TrackingRepository.java, TrackingHistoryRepository.java
│       ├── entity/Tracking.java, TrackingHistory.java
│       ├── scheduler/LocationSimulator.java
│       └── client/NotificationClient.java   (Feign interface)
│
└── notification-service/
    └── src/main/java/.../
        ├── controller/NotificationController.java
        ├── service/NotificationService.java
        ├── repository/NotificationRepository.java
        └── entity/Notification.java
```

Each service gets its own `pom.xml`, its own `application.yml` (port, DB credentials, Eureka URL), and its own MySQL schema.

**Testing:** JUnit 5 + Mockito for service-layer unit tests; `@SpringBootTest` + `MockMvc` for controller integration tests; an `h2`/test profile (or Testcontainers, if you want to go further) so tests don't depend on a running MySQL instance.

**Deployment:** For the demo, running all 6 services locally on separate ports is sufficient. If you want a stronger "Deploy system" story for your report, containerize each service with a `Dockerfile` and wire them together with a single `docker-compose.yml` (Eureka, Gateway, 4 services, MySQL) — this is a well-understood, low-effort way to make the "highly available, deployable system" requirement visibly real in a demo.

---

## 12. Complete Request Flow — Booking a Shipment

1. Customer logs in (`POST /api/auth/login` → Gateway → Auth Service) and receives a JWT.
2. Client sends `POST /api/shipments` with `Authorization: Bearer <token>` and the booking payload → hits Gateway (`:8080`).
3. Gateway's JWT filter validates the token, then forwards to `lb://SHIPMENT-SERVICE` (Eureka resolves an available instance).
4. Shipment Service validates the payload, generates a unique tracking number, and saves the shipment (`status = BOOKED`) to `shipment_db`.
5. Shipment Service calls Tracking Service via its Feign client: `POST /api/tracking/init { shipmentId, trackingNumber }` — resolved and load-balanced through Eureka.
6. Tracking Service creates the initial tracking record (`status = BOOKED`, pickup location) in `tracking_db` and returns an acknowledgment.
7. Shipment Service returns `201 Created` with the shipment details and tracking number, which flows back to the client through the Gateway.

---

## 13. Complete Request Flow — Tracking a Shipment

1. Client sends `GET /api/tracking/{trackingNumber}` with a valid JWT → Gateway.
2. Gateway validates the JWT and routes to `lb://TRACKING-SERVICE` (load-balanced if multiple instances are running).
3. Tracking Service fetches the latest record from `tracking_db` (and optionally the checkpoint list from `tracking_history`).
4. Response — `{ trackingNumber, status, currentLocation, lastUpdatedAt, history[] }` — flows back through the Gateway to the client.
5. The client re-polls this endpoint every few seconds for near-real-time updates.

---

## 14. Complete Request Flow — Shipment Location Changes

1. A location/status change is triggered either by:
   - the Tracking Service's `@Scheduled` job advancing the shipment to its next simulated checkpoint, or
   - a manual `PATCH /api/tracking/{trackingNumber}/update` call (simulating a courier device GPS ping) — if this comes from outside, it also passes through the Gateway with a JWT, likely with a `COURIER` role.
2. Tracking Service updates the `tracking` row (new location/status) and inserts an audit row into `tracking_history`.
3. Tracking Service decides if the change is notification-worthy (e.g., reaching `OUT_FOR_DELIVERY` or `DELIVERED`, or every checkpoint — your call for the demo).
4. If so, it calls Notification Service via Feign: `POST /api/notifications { shipmentId, customerId, status, message }`.
5. Notification Service persists the notification record and simulates dispatch, returning an acknowledgment.
6. Tracking Service returns success to whatever triggered the update (internal scheduler, or the PATCH caller via the Gateway).
7. The next time the customer polls `GET /api/tracking/{trackingNumber}`, they see the updated status/location.

---

## Summary — mapping back to the problem statement's tasks

| Task from problem statement | Where it's covered |
|---|---|
| Implement JWT authentication | §6 |
| Shipment Service handles booking | §2, §12 |
| Tracking Service updates location/status | §2, §9, §14 |
| Notification Service alerts users | §2, §10 |
| Inter-service communication (Shipment → Tracking → Notification) | §4, §12, §14 |
| Register with Eureka | §7 |
| Route via API Gateway | §5 |
| Enable load balancing | §8 |
| Write unit & integration tests | §11 |
| Deploy system | §11 |
