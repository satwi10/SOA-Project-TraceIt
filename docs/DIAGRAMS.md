# TraceIt Logistics — Architecture Diagrams

This document contains Mermaid-rendered visual models detailing the use cases, container deployment topology, and core runtime sequence flows for the TraceIt Logistics SOA platform.

---

## 1. System Use Case Diagram

The use case diagram models the interactions between the primary actors (Customer, Courier, Administrator, and an Optional Simulation Scheduler) and the microservices system boundaries. In standard operations, all route progression is courier-manual via UC-07.

```mermaid
flowchart LR
    Customer((Customer))
    Courier((Courier))
    Admin((Administrator))
    Scheduler((Optional Telemetry<br>Simulator))

    subgraph TraceIt_System ["TraceIt Logistics Platform Boundary"]
        UC01(["UC-01: Register & Authenticate (JWT)"])
        UC02(["UC-02: Book Shipment Order"])
        UC03(["UC-03: View Personal Shipment History"])
        UC04(["UC-04: Track Live Telemetry & Route Map"])
        UC05(["UC-05: Receive Milestone Alerts"])
        UC06(["UC-06: Audit Notification History"])
        UC07(["UC-07: Dispatch Waypoint Geolocation (Primary)"])
        UC08(["UC-08: Simulate Step-by-Step Route (Optional Test Component)"])
        UC09(["UC-09: Edge Route & Rate Limit Requests"])
        UC10(["UC-10: Dynamic Discovery & Health Check"])
    end

    Customer --> UC01
    Customer --> UC02
    Customer --> UC03
    Customer --> UC04
    Customer --> UC05
    Customer --> UC06

    Courier --> UC01
    Courier --> UC07

    Scheduler --> UC08
    Scheduler --> UC05

    Admin --> UC01
    Admin --> UC03
    Admin --> UC07
    Admin --> UC10
```

---

## 2. Component & Container Deployment Diagram

The container deployment diagram illustrates the **7 container topology** connected via the Docker bridge network `traceit-network`, detailing port mappings, inter-service HTTP/Feign channels, Eureka discovery registration, and database-per-service isolation.

```mermaid
flowchart TB
    Client["Client Applications<br>(React 19 Frontend :5173 / Postman)"]

    subgraph Docker_Host ["Docker Network: traceit-network"]
        
        subgraph Gateway_Container ["Container 1: api-gateway (:8080)"]
            GW["Spring Cloud Gateway<br>• JwtAuthenticationFilter<br>• TrackingRateLimiter (15 req/s)<br>• CorrelationIdFilter<br>• Spring Cloud LoadBalancer"]
        end

        subgraph Eureka_Container ["Container 2: eureka-server (:8761)"]
            EUK["Netflix Eureka Registry<br>• Heartbeat Monitor (30s)<br>• Instance Registry Map"]
        end

        subgraph Auth_Container ["Container 3: auth-service (:8081)"]
            AUTH["Auth Microservice<br>• BCrypt Password Encoder<br>• HMAC-SHA256 JWT Generator"]
        end

        subgraph Shipment_Container ["Container 4: shipment-service (:8082)"]
            SHIP["Shipment Microservice<br>• Booking Controller<br>• OpenFeign TrackingClient (with fallback)"]
        end

        subgraph Tracking_Container ["Container 5: tracking-service (:8083)"]
            TRACK["Tracking Microservice<br>• Telemetry & Waypoint Engine<br>• LocationSimulator (Optional Simulator)<br>• OpenFeign NotificationClient (with fallback)"]
        end

        subgraph Notification_Container ["Container 6: notification-service (:8084)"]
            NOTIF["Notification Microservice<br>• Multi-Channel Alert Dispatcher<br>• Customer Audit Repository"]
        end

        subgraph MySQL_Container ["Container 7: mysql (:3307->3306)"]
            DB_AUTH[("auth_db<br>users")]
            DB_SHIP[("shipment_db<br>shipments")]
            DB_TRACK[("tracking_db<br>tracking<br>tracking_history")]
            DB_NOTIF[("notification_db<br>notifications")]
        end
    end

    %% Client entry
    Client -->|HTTPS / REST :8080| GW

    %% Gateway to Microservices
    GW -->|lb://AUTH-SERVICE :8081| AUTH
    GW -->|lb://SHIPMENT-SERVICE :8082| SHIP
    GW -->|lb://TRACKING-SERVICE :8083| TRACK
    GW -->|lb://NOTIFICATION-SERVICE :8084| NOTIF

    %% Eureka Registration
    AUTH -.->|Heartbeat / Discovery| EUK
    SHIP -.->|Heartbeat / Discovery| EUK
    TRACK -.->|Heartbeat / Discovery| EUK
    NOTIF -.->|Heartbeat / Discovery| EUK
    GW -.->|Fetch Registry| EUK

    %% Inter-service OpenFeign
    SHIP -->|OpenFeign REST<br>POST /api/tracking/init| TRACK
    TRACK -->|OpenFeign REST<br>POST /api/notifications| NOTIF

    %% Database Isolation
    AUTH -->|JDBC| DB_AUTH
    SHIP -->|JDBC| DB_SHIP
    TRACK -->|JDBC| DB_TRACK
    NOTIF -->|JDBC| DB_NOTIF
```

---

## 3. Core Sequence Diagrams

### 3.1. Sequence Diagram: User Authentication & JWT Issuance

```mermaid
sequenceDiagram
    autonumber
    actor User as Client / User
    participant GW as api-gateway (:8080)
    participant Auth as auth-service (:8081)
    participant DB as MySQL (auth_db)

    User->>GW: POST /api/auth/login { username, password }
    Note over GW: CorrelationIdFilter assigns X-Correlation-Id
    GW->>Auth: Forward to lb://AUTH-SERVICE
    Auth->>DB: SELECT * FROM users WHERE username = ?
    DB-->>Auth: Return User entity (with BCrypt hash)
    Auth->>Auth: passwordEncoder.matches(raw, hash)
    alt Invalid Password
        Auth-->>GW: 401 Unauthorized { "error": "Invalid credentials" }
        GW-->>User: 401 Unauthorized
    else Valid Password
        Auth->>Auth: Generate HMAC-SHA256 JWT (claims: userId, username, role, exp=1h)
        Auth-->>GW: 200 OK { token, username, role, userId }
        GW-->>User: 200 OK with Bearer Token & Correlation Header
    end
```

### 3.2. Sequence Diagram: Shipment Booking & Synchronous Tracking Initialization

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Authenticated Customer
    participant GW as api-gateway (:8080)
    participant Ship as shipment-service (:8082)
    participant Track as tracking-service (:8083)
    participant DB_Ship as MySQL (shipment_db)
    participant DB_Track as MySQL (tracking_db)

    Customer->>GW: POST /api/shipments { pickup, delivery, details }<br>[Auth: Bearer JWT]
    Note over GW: JwtAuthenticationFilter validates signature & expiry
    Note over GW: Injects X-User-Id: 101, X-Role: ROLE_CUSTOMER
    GW->>Ship: Forward to lb://SHIPMENT-SERVICE
    Ship->>Ship: Generate trackingNumber = "SWIFT-A1B2C3D4"
    Ship->>DB_Ship: INSERT INTO shipments (status='BOOKED', customer_id=101, ...)
    DB_Ship-->>Ship: Shipment ID = 50

    Ship->>Track: OpenFeign: POST /api/tracking/init { shipmentId: 50, trackingNumber, customerId: 101 }
    Track->>DB_Track: INSERT INTO tracking (status='BOOKED', shipment_id=50, ...)
    Track->>DB_Track: INSERT INTO tracking_history (checkpoint='Booking Recorded', ...)
    DB_Track-->>Track: Initialized
    Track-->>Ship: 200 OK { trackingNumber, currentStatus: "BOOKED" }

    Ship-->>GW: 201 Created { id: 50, trackingNumber: "SWIFT-A1B2C3D4", status: "BOOKED" }
    GW-->>Customer: 201 Created
```

### 3.3. Sequence Diagram: Courier Waypoint Geolocation & Notification Dispatch

```mermaid
sequenceDiagram
    autonumber
    actor Courier as Field Courier
    participant GW as api-gateway (:8080)
    participant Track as tracking-service (:8083)
    participant Notif as notification-service (:8084)
    participant DB_Track as MySQL (tracking_db)
    participant DB_Notif as MySQL (notification_db)

    Courier->>GW: PATCH /api/tracking/SWIFT-A1B2C3D4/update<br>{ status: "IN_TRANSIT", checkpointName: "Regional Hub", lat: 17.385, lng: 78.486 }<br>[Auth: Bearer JWT]
    Note over GW: JwtAuthenticationFilter verifies role == ROLE_COURIER
    alt Role is ROLE_CUSTOMER
        GW-->>Courier: 403 Forbidden (Access Denied)
    else Role is ROLE_COURIER
        GW->>Track: Forward PATCH with X-Correlation-Id
        Track->>DB_Track: SELECT * FROM tracking WHERE tracking_number = ?
        alt Shipment Already DELIVERED
            Track-->>GW: 409 Conflict (Shipment already delivered)
            GW-->>Courier: 409 Conflict
        else Active Shipment
            Track->>DB_Track: UPDATE tracking SET status='IN_TRANSIT', lat=17.385, lng=78.486
            Track->>DB_Track: INSERT INTO tracking_history (checkpoint='Regional Hub', status='IN_TRANSIT', ...)
            
            Track->>Notif: OpenFeign: POST /api/notifications { shipmentId, customerId, status, checkpoint }
            Notif->>DB_Notif: INSERT INTO notifications (channel='EMAIL', status='SENT', ...)
            DB_Notif-->>Notif: Notification persisted
            Notif-->>Track: 200 OK
            
            Track-->>GW: 200 OK (Updated Tracking Payload)
            GW-->>Courier: 200 OK (Telemetry Updated)
        end
    end
```

### 3.4. Sequence Diagram: Resilient Fallback Boundary (Downstream Service Outage)

```mermaid
sequenceDiagram
    autonumber
    actor Courier as Field Courier
    participant GW as api-gateway (:8080)
    participant Track as tracking-service (:8083)
    participant Notif as notification-service (OFFLINE)
    participant DB_Track as MySQL (tracking_db)

    Courier->>GW: PATCH /api/tracking/SWIFT-A1B2C3D4/update { status: "OUT_FOR_DELIVERY", lat, lng }
    GW->>Track: Forward valid courier update
    Track->>DB_Track: UPDATE tracking & INSERT tracking_history
    DB_Track-->>Track: Telemetry successfully persisted

    Track->>Notif: OpenFeign: POST /api/notifications
    Note over Notif: Connection Refused (Service Down)
    Notif--xTrack: Exception thrown (503 / ConnectException)
    
    Note over Track: Feign Fallback / Exception Boundary catches error
    Note over Track: Logs WARN: "Failed to send notification via Feign... tracking update still preserved"
    
    Track-->>GW: 200 OK { trackingNumber: "SWIFT-A1B2C3D4", status: "OUT_FOR_DELIVERY" }
    Note over GW: Zero cascading failure. Core tracking update succeeds 100%.
    GW-->>Courier: 200 OK
```
