# BlastRadius — Internal Architecture

> A detailed walkthrough of how BlastRadius works under the hood.

---

## Table of Contents

1. [System Overview](#1-system-overview)
2. [Service Map & Responsibilities](#2-service-map--responsibilities)
3. [Event Flow (End-to-End Incident)](#3-event-flow-end-to-end-incident)
4. [Blast Radius Algorithm](#4-blast-radius-algorithm)
5. [Anomaly Detection Models](#5-anomaly-detection-models)
6. [Database Design](#6-database-design)
7. [Kafka Event Contracts](#7-kafka-event-contracts)
8. [WebSocket War Room](#8-websocket-war-room)
9. [SLA / Error Budget Engine](#9-sla--error-budget-engine)
10. [Multi-Tenant Org Model](#10-multi-tenant-org-model)
11. [Security & Auth](#11-security--auth)
12. [Resilience & Failure Modes](#12-resilience--failure-modes)
13. [Observability](#13-observability)

---

## 1. System Overview

BlastRadius is a **distributed incident command platform** built as a collection of Spring Boot microservices. It ingests service health telemetry, models a live dependency graph, and when a service degrades, automatically:

1. Detects the anomaly (threshold + statistical models)
2. Computes the blast radius (which other services are likely affected)
3. Creates an incident with correlated metadata
4. Escalates to on-call engineers via multi-tier policies
5. Opens a collaborative war room (WebSocket-based chat + timeline)
6. Triggers automated runbook remediation
7. Tracks SLA / error budgets in real time
8. Generates a postmortem report upon resolution

### Architecture Style

- **Event-driven choreography** — Kafka is the backbone; services communicate asynchronously via topics
- **One synchronous call** — The blast radius computation calls the Dependency Graph Service via REST (protected by a circuit breaker)
- **Database-per-service** — Each service owns its own Postgres schema; no shared databases
- **Real-time via WebSockets** — The War Room uses WebSocket for live chat and timeline push

### Request flow (high level)

```
Telemetry → Kafka → Anomaly Detection → Kafka → Incident Orchestration
                                                       │
                                            ┌──────────┴──────────┐
                                            ▼                     ▼
                                     Service Registry      Escalation Service
                                     (blast radius calc)   (timers + notify)
                                            │                     │
                                            ▼                     ▼
                                     Kafka (incident.*)    Kafka + MailHog
                                            │
                                    ┌───────┴────────┐
                                    ▼                ▼
                                War Room        Runbook Automation
                              (WebSocket)       (auto-remediation)
                                    │
                                    ▼
                              Postmortem Generator
```

---

## 2. Service Map & Responsibilities

| Service | Port | DB | Kafka Topics | Responsibility |
|---------|------|----|--------------|----------------|
| **API Gateway** | 8080 | — | — | Route all requests; single entry point; CORS; load-balanced across 2 replicas |
| **Auth Service** | 8081 | `postgres-auth` | — | Register/login, JWT generation, org management, user validation |
| **Service Registry** | 8082 | `postgres-registry` + Neo4j | — | Service catalog, dependency graph management, blast radius computation |
| **Telemetry Ingestion** | 8083 | — | `metrics.raw` (producer) | Accept health metrics from monitored services, publish to Kafka |
| **Anomaly Detection** | 8084 | Redis | `metrics.raw` (consumer), `signal.detected` (producer) | Detect anomalies via threshold + statistical models; emit signals |
| **Incident Orchestration** | 8085 | `postgres-incident` | `signal.detected` (consumer), `incident.*` (producer) | Create/update/resolve incidents; compute blast radius via REST call |
| **Escalation Notification** | 8086 | Redis | `incident.*` (consumer), `notification.send` (producer) | Timer-based escalation tiers; email via MailHog |
| **War Room** | 8087 | `postgres-warroom` | `war-room.event` (bi-directional) | WebSocket chat + auto-generated timeline per incident |
| **Runbook Automation** | 8088 | `postgres-runbook` | `runbook.trigger` (consumer) | Execute pre-defined remediation actions |
| **Postmortem** | 8089 | `postgres-postmortem` | `postmortem.generate` (consumer) | Generate Markdown/PDF postmortem reports |
| **Chaos/Demo Generator** | 8090 | — | `metrics.raw` (producer) | Simulate traffic, inject failures for demos |
| **SLA / Error Budget** | 8091 | `postgres-sla` | `metrics.raw` (consumer) | Track SLOs, compute error budget burn-down |

### Supporting Infrastructure

| Component | Purpose |
|-----------|---------|
| **PostgreSQL (×8)** | Persistent storage per service |
| **Kafka** | Event bus (9 topics, 3 partitions each) |
| **Redis** | Sliding window for anomaly detection + seasonal baselines + escalation timers |
| **Neo4j** | Weighted dependency graph for blast radius computation (confidence decay + historical co-occurrence) |
| **MailHog** | Email capture for dev/testing |
| **Nginx** | Reverse proxy, TLS termination, load balancing across API gateway replicas |
| **Prometheus + Grafana** | Metrics collection and dashboards |

---

## 3. Event Flow (End-to-End Incident)

### Step-by-step trace of one incident

```
 1. metrics.raw ───→ Anomaly Detection
                          │
 2. signal.detected ─────┤
                          │
 3. incident.created ─────┤
                          │
 4. incident.updated ─────┤
                          │
 5. incident.resolved ─────┘
```

**Detailed trace:**

1. **Telemetry Ingestion** receives a `POST /api/telemetry/metrics` with service health data. It publishes the raw JSON to `metrics.raw` on Kafka.

2. **Anomaly Detection** consumes `metrics.raw`. For each metric:
   - Records it in a Redis sorted set (sliding window per service, 5 minute TTL)
   - Runs the **SeasonalAnomalyDetector** (Z-score against hour-of-day baseline) and the **legacy threshold detector** as fallback
   - If anomalous, publishes a `signal.detected` event with severity + reasons + window count

3. **Incident Orchestration** consumes `signal.detected`:
   - Checks deduplication by `correlationKey`
   - Calls **Service Registry** (REST) to compute blast radius from the dependency graph
   - Creates an `Incident` entity in Postgres
   - Publishes `incident.created` to Kafka
   - On updates (acknowledge/resolve), publishes `incident.updated` or `incident.resolved`

4. **Escalation Notification** consumes `incident.*`:
   - On `incident.created`: starts escalation timer in Redis (e.g. 5 min → acknowledge, 15 min → escalate to tier 2)
   - On `incident.acknowledged`: cancels escalation timer
   - On timeout: sends email via MailHog (SMTP on port 1025, UI on 8025)
   - Publishes `notification.send` events

5. **War Room** consumes `incident.*`:
   - On `incident.created`: creates a war room session
   - WebSocket connections receive live timeline events
   - Chat messages published to `war-room.event`

6. **Runbook Automation** consumes `runbook.trigger`:
   - Looks up runbook scripts in Postgres
   - Executes steps (simulated: logs + updates incident status)
   - Publishes results back to `incident.updated`

7. **Postmortem** consumes `postmortem.generate`:
   - When incident is resolved, generates a Markdown report
   - Stores in Postgres; available via REST API

8. **SLA/Error Budget** consumes `metrics.raw`:
   - Tracks error budget consumption per service/SLO
   - Exposes REST endpoints for budget status and history

---

## 4. Blast Radius Algorithm

The blast radius computation is the core intellectual property of the system. It determines *which other services are likely affected* when a given service fails.

### Dual Implementation

#### Phase 1-2: Recursive CTE on adjacency list (Postgres)

```sql
WITH RECURSIVE transitive_deps AS (
    SELECT d.dependent_id, d.dependency_id, 1 AS depth, d.type
    FROM dependencies d
    WHERE d.dependency_id = :serviceId
    UNION ALL
    SELECT d.dependent_id, d.dependency_id, td.depth + 1, d.type
    FROM dependencies d
    JOIN transitive_deps td ON d.dependency_id = td.dependent_id
    WHERE td.depth < :maxDepth
)
SELECT * FROM transitive_deps;
```

- Simple and effective for small graphs (< 500 services)
- No weighted scoring, no historical context
- Used as fallback when Neo4j is unavailable

#### Phase 3+: Neo4j Graph with Confidence Decay

The Neo4j model uses a **confidence-decayed propagation algorithm**:

```
For each affected service at distance d:
    confidence = base_confidence * (decay_factor ^ d)
    score = confidence * historical_cooccurrence_ratio
```

- **Nodes**: Services (with properties: name, owner, status, historical uptime)
- **Relationships**: `DEPENDS_ON` (with weight property based on criticality)
- **Traversal**: BFS with configurable max depth and confidence threshold

**Historical co-occurrence**: The system tracks how often pairs of services have failed together in past incidents. This ratio is stored as a relationship property and factored into the score:

```
cooccurrence_ratio(A,B) = incidents_with_both_failing(A,B) / incidents_with_A_failing
```

**Example output:**
```json
{
  "sourceService": "payment-service",
  "estimatedAffectedServices": [
    {"name": "checkout-service", "confidence": 0.95, "depth": 1, "reason": "direct_dependency"},
    {"name": "order-service", "confidence": 0.85, "depth": 1, "reason": "direct_dependency"},
    {"name": "notification-service", "confidence": 0.72, "depth": 2, "reason": "transitive_via_order"},
    {"name": "invoice-service", "confidence": 0.45, "depth": 2, "reason": "transitive + low_cooccurrence"}
  ],
  "totalAffected": 4
}
```

---

## 5. Anomaly Detection Models

### Hybrid Approach (Phase 4)

The system runs **two detectors in parallel**:

#### 1. Legacy Threshold Detector (always active)

Static thresholds defined in code:
| Metric | Threshold |
|--------|-----------|
| Response time | > 2000 ms |
| HTTP status | >= 500 |
| CPU usage | > 90% |
| Memory usage | > 95% |

Severity = count of thresholds breached (capped at 5).

#### 2. Seasonal/Statistical Detector (primary)

Uses a **Z-score** approach with **hour-of-day seasonality** stored in Redis:

```
For each (service, metric, hour-bucket):
    baseline = mean of last 1000 observations
    stddev   = standard deviation of last 1000 observations
    z_score  = |current_value - baseline| / stddev
    anomalous = z_score > 2.5
```

- **Hour buckets**: 24 buckets (0-23) based on UTC hour — captures daily traffic patterns
- **Redis storage**: Running list per key, trimmed to 1000 entries; TTL of 7 days
- **Cold start**: Falls back to static thresholds until 10+ samples exist per bucket
- **Advantage**: Adapts to normal traffic spikes (e.g. higher latency during peak hours is not flagged)

### Burst Detection

A sliding window in Redis counts heartbeats per service over 5 minutes. If count > 100, an additional "burst rate" reason is added to the anomaly signal.

---

## 6. Database Design

The project uses **database-per-service** with 8 Postgres databases and 1 Neo4j graph:

### Postgres Schemas

**auth** (`blastradius_auth`):
- `users` — id, username, password (bcrypt), email, role, org_id, created_at
- `organizations` — id, name, description, owner_email, created_at

**service-registry** (`blastradius_registry`):
- `services` — id, name, description, owner, status, org_id, created_at
- `dependencies` — id, service_id, dependency_id, type, weight

**incident-orchestration** (`blastradius_incidents`):
- `incidents` — id, title, description, severity, status, affected_service, blast_radius_json, correlation_key, org_id, created_at, acknowledged_at, resolved_at
- `outbox_events` — id, aggregate_id, event_type, payload, status, created_at

**war-room** (`blastradius_warroom`):
- War room sessions, messages, timeline events

**runbook-automation** (`blastradius_runbook`):
- Runbook definitions, execution logs

**postmortem** (`blastradius_postmortem`):
- `postmortem_reports` — id, incident_id, title, service_name, severity, timeline_json, blast_radius_json, report_markdown, created_at

**sla** (`blastradius_sla`):
- `sla_objectives` — id, service_name, target_availability, window_days, owner
- `error_budget_snapshots` — id, service_name, total_budget_seconds, consumed_seconds, remaining_percent, violation_count, total_requests, snapshot_time, window_start, window_end

### Neo4j Graph

Used for the confidence-decayed blast radius computation:
- **Nodes**: Service (name, owner, status)
- **Relationships**: DEPENDS_ON (weight, cooccurrence_ratio)

### Why Not a Single DB?

- **Isolation**: One service's schema change doesn't affect others
- **Independent scaling**: Each DB can be scaled separately
- **Team autonomy**: Each service owns its data
- **Trade-off**: Composed views (e.g., incident detail page) require multiple queries

---

## 7. Kafka Event Contracts

### Topics and Payloads

| Topic | Partitions | Producer | Consumers | Payload |
|-------|-----------|----------|-----------|---------|
| `metrics.raw` | 3 | Telemetry Ingestion, Chaos Generator | Anomaly Detection, SLA Error Budget | `{serviceName, responseTimeMs, statusCode, cpuUsage, memoryUsage, timestamp}` |
| `signal.detected` | 3 | Anomaly Detection | Incident Orchestration | `{serviceName, severity, reasons[], metrics{}, windowCount, detector, timestamp}` |
| `incident.created` | 3 | Incident Orchestration | Escalation, War Room | `{incidentId, title, severity, affectedService, blastRadius{}, timestamp}` |
| `incident.updated` | 3 | Incident Orchestration | Escalation, War Room | `{incidentId, status, ...}` |
| `incident.resolved` | 3 | Incident Orchestration | Escalation, War Room, Postmortem | `{incidentId, resolution, ...}` |
| `notification.send` | 3 | Escalation | — | `{type, recipient, subject, body}` |
| `war-room.event` | 3 | War Room | War Room (multi-instance relay) | `{incidentId, type, userId, message, timestamp}` |
| `runbook.trigger` | 3 | Incident Orchestration | Runbook Automation | `{incidentId, runbookId, ...}` |
| `postmortem.generate` | 3 | Incident Orchestration | Postmortem | `{incidentId, title, serviceName, severity, timelineEvents[], blastRadius{}, reasons[]}` |

### Delivery Guarantees

- **At-least-once** delivery — Kafka consumer offsets are committed after processing
- **Idempotent consumers** — Each event carries a correlation key or natural key for deduplication
- **Outbox pattern** — Incident Orchestration uses an outbox table to reliably publish events without dual-write problems

---

## 8. WebSocket War Room

The War Room provides real-time collaboration for incident responders.

### Connection Flow

```
Client → Nginx (TLS wss://) → API Gateway → WebSocket (war-room:8087)
```

- Nginx upgrades HTTP to WebSocket via `Upgrade` / `Connection` headers
- API Gateway proxies `/ws/**` to the War Room service
- The War Room service manages WebSocket connections per incident

### Features

- **Chat**: Messages published to `war-room.event` topic and broadcast to all WebSocket clients in the same incident session
- **Auto-generated timeline**: When incident lifecycle events (`incident.created`, `incident.updated`, `incident.resolved`) are consumed, they're automatically inserted into the timeline
- **Horizontal scaling**: WebSocket connections are not sticky; the `war-room.event` Kafka topic acts as a pub/sub relay across instances

### WebSocket Message Types

```json
// Client → Server
{"type": "message", "incidentId": "123", "text": "Investigating database connection pool exhaustion"}

// Server → Client (broadcast)
{"type": "message", "userId": "alice", "text": "...", "timestamp": "..."}

// Server → Client (system event)
{"type": "timeline", "event": "incident.created", "data": {...}, "timestamp": "..."}
```

---

## 9. SLA / Error Budget Engine

### How It Works

1. **SLO Definition**: Each service has an `SlaObjective` with a target availability (e.g., 99.9%) and a window (e.g., 30 days).

2. **Total Budget**: Computed as `window_duration_seconds × (1 - target_availability)`. For a 99.9% SLO over 30 days: `2,592,000 × 0.001 = 2,592 seconds` of allowed downtime.

3. **Real-time Consumption**: The `MetricsConsumer` listens on `metrics.raw`. When a metric indicates failure (status >= 500 or response time exceeding SLO), it increments `consumedSeconds` and `violationCount`.

4. **Budget Remaining**: `(total - consumed) / total × 100%`. When this hits 0%, the error budget is exhausted.

5. **Snapshots**: Stored in Postgres for historical trending via the REST API (`GET /api/sla/budget/{serviceName}/history`).

### REST API

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/sla/objectives` | GET | List all SLOs |
| `/api/sla/objectives/{serviceName}` | GET | Get SLO for a service |
| `/api/sla/objectives` | POST | Create SLO |
| `/api/sla/objectives/{serviceName}` | PUT | Update SLO |
| `/api/sla/objectives/{serviceName}` | DELETE | Delete SLO |
| `/api/sla/budget/{serviceName}` | GET | Latest budget snapshot |
| `/api/sla/budget/{serviceName}/history` | GET | Historical snapshots |
| `/api/sla/budget/{serviceName}/recalculate` | POST | Force recalculation |

---

## 10. Multi-Tenant Org Model

### Data Model

```
Organization (id, name, description, ownerEmail)
    │
    ├── User (orgId → Organization.id)
    ├── Service (orgId → Organization.id)
    └── Incident (orgId → Organization.id)
```

### JWT Claims

Every JWT token carries:
```json
{
  "sub": "username",
  "role": "USER|ADMIN",
  "orgId": 1
}
```

### Scoping

- Services can filter by `?orgId=` query parameter
- Incidents can filter by `?orgId=` query parameter
- When creating resources, the `orgId` from the token or request body is used
- First user to create an org gets `ADMIN` role

---

## 11. Security & Auth

### Authentication Flow

```
POST /api/auth/register  →  User created (bcrypt)
POST /api/auth/login     →  JWT returned (HMAC-SHA256)
```

### JWT Token

- **Header**: `Authorization: Bearer <token>`
- **Payload**: `sub` (username), `role`, `orgId`, `iat`, `exp`
- **Validation**: Symmetric HMAC key (configured via `app.jwt.secret`)
- **Expiration**: Configurable via `app.jwt.expiration-ms`

### Authorization

The `JwtAuthFilter` intercepts every request and sets the Spring Security context:
- Public endpoints: `/api/auth/**`, `/health`, `/actuator/**`
- All other endpoints: require valid JWT (`ROLE_USER` or `ROLE_ADMIN`)

### CORS

The API Gateway has a CORS filter allowing all origins, methods, and headers for development convenience.

---

## 12. Resilience & Failure Modes

### Circuit Breaker (Resilience4j)

The synchronous blast radius REST call (Incident Orchestration → Service Registry) is protected by a Resilience4j circuit breaker:

- **Sliding window**: 10 calls
- **Failure threshold**: 50%
- **Open duration**: 30 seconds
- **Fallback**: Returns `{"error": "Blast radius unavailable"}` and the incident is created without blast radius data

### Graceful Degradation

| Failure | Effect | Recovery |
|---------|--------|----------|
| Service Registry down | Incidents created without blast radius | Auto-retry when service recovers |
| Kafka unavailable | Events queued in memory (limited) | Service restart replays from last offset |
| Redis down | Anomaly detection uses static thresholds only | Auto-reconnect |
| Neo4j down | Service Registry falls back to Postgres CTE | Auto-reconnect |
| Postgres down per service | That service is unavailable | DB auto-restart (Docker restart policy) |

### Idempotency & Deduplication

- Incidents are deduplicated by `correlationKey`
- Kafka consumers are idempotent: repeated messages with the same key are ignored after first processing
- The outbox pattern ensures exactly one incident.created event per anomaly signal

---

## 13. Observability

### Metrics (Micrometer + Prometheus)

Every service exposes:
- JVM metrics (memory, threads, GC)
- HTTP request counters and timers
- Kafka producer/consumer metrics
- Custom business metrics (incidents created, anomalies detected)

Prometheus scrapes all services at `/actuator/prometheus`. Grafana (port 3001) provides dashboards.

### Health Checks

Each service has:
- `/health` — Custom endpoint returning `{service, status, timestamp}`
- `/actuator/health` — Spring Boot health with DB, Kafka, Redis status
- `/actuator/info` — Service metadata

### Logging

All services log via SLF4J to stdout (captured by Docker). Key events are logged at INFO level:
- Anomaly signals detected
- Incidents created/resolved
- Blast radius computation results
- Error budget updates
- Escalation timer expirations

---

## Technology Stack Summary

| Layer | Technology |
|-------|-----------|
| **Runtime** | Java 21 + Spring Boot 3.4 |
| **Build** | Maven 3.9 (multi-module) |
| **Event Bus** | Apache Kafka 4.0 (KRaft mode) |
| **Databases** | PostgreSQL 16, Neo4j 5, Redis 7 |
| **Graph** | Neo4j (confidence-decayed traversal) |
| **Cache/Timers** | Redis (sorted sets, hash maps, TTL) |
| **Auth** | JWT (jjwt), bcrypt, Spring Security |
| **Resilience** | Resilience4j circuit breaker |
| **Real-time** | WebSocket (raw Spring WebSocket handler) |
| **API Gateway** | Spring Cloud Gateway |
| **Reverse Proxy** | Nginx (TLS, load balancing) |
| **CI/CD** | Jenkins (shared pipeline) |
| **Observability** | Micrometer, Prometheus, Grafana |
| **Containerization** | Docker, Docker Compose |
| **Email (dev)** | MailHog |
