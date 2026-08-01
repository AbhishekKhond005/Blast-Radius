# BlastRadius — A Distributed Incident Command Platform

A complete, interview-ready project plan for a Master's-level resume project.

---

## 1. Project Idea

### Three candidates

**A. BlastRadius — Event-Driven Incident Command Platform**
A mini "PagerDuty + Statuspage" that ingests service health telemetry, models a live dependency graph between microservices, and when something breaks, computes *who else is likely affected* (blast radius), auto-opens an incident, escalates to on-call, runs automated remediation, and generates a postmortem — all in real time via a collaborative "war room."

**B. MeterMesh — Distributed API Marketplace & Metering Gateway**
A self-service API marketplace (like a mini RapidAPI/Stripe) where third-party developers register APIs, consumers subscribe, and every request is metered, rate-limited (distributed token bucket via Redis), billed, and monitored for usage anomalies/fraud.

**C. ReRoute — Saga-Based Travel Disruption Rebooking Orchestrator**
When a flight is cancelled, this orchestrates a saga across mock airline/hotel/car-rental services to automatically rebook a traveler, with compensating transactions if any leg fails.

### Why BlastRadius wins

- **Genuinely non-CRUD core:** the "blast radius" computation is a real graph algorithm (weighted traversal + confidence decay), not a form-to-database mapping.
- **It's meta and memorable:** you're building a system *about* microservices reliability *using* microservices — a strong story ("I understood distributed systems well enough to build tooling for them").
- **Every hard system-design topic falls out naturally:** event-driven architecture, graph algorithms, real-time collaboration (WebSockets), resilience patterns, eventual consistency, and observability aren't bolted on — they're required by the problem itself.
- **B is good but crowded** — "build your own API gateway/rate limiter" is a common portfolio trope, so it's harder to look original even though it's technically solid.
- **C is elegant but narrower** — it's a great saga-pattern showcase but doesn't naturally demand a dependency graph, real-time collaboration, or observability depth the way BlastRadius does. It's a one-trick (saga) project; BlastRadius is a five-trick project.

---

## 2. Problem Statement

In any real microservices system, when one service degrades, the failure doesn't stay contained — it ripples through everything that depends on it. Engineers responding to an incident typically waste the first 10–20 minutes just answering: *"What else does this affect? Who owns those services? Have we seen this before?"* They do this by manually tabbing through dashboards, Slack, and tribal knowledge.

Commercial tools like PagerDuty/Opsgenie are excellent at *notifying* people, and tools like Backstage are decent at *cataloguing* services — but almost none of them combine a **live dependency graph** with **automatic blast-radius estimation** and **real-time collaborative incident timelines** in one coherent system. That gap is the interesting part: it's not "let's build another alerting tool," it's "let's build the triage brain that today's tools are missing."

This is not overdone as a student project because it forces you to solve a genuine distributed-systems problem (graph-based impact estimation under uncertainty) rather than gluing together a form and a database.

---

## 3. Core Features

**User-facing**
- Service catalog / self-registration (services declare their dependencies)
- Live dependency graph visualization
- Real-time incident dashboard with severity, status, and affected-service list
- Collaborative "war room" per incident (chat + auto-generated timeline via WebSocket)
- On-call schedules & escalation policy configuration
- Auto-generated postmortem report (Markdown/PDF) after resolution
- SLA / error-budget burn-down view per service

**Backend / non-obvious**
- **Confidence-weighted blast radius algorithm** *(the clever feature)*: instead of naively marking every downstream dependency as "affected," it propagates impact across the graph with a **decay factor per hop** and boosts the score using a **historical co-occurrence matrix** (services that have actually gone down together in past incidents get a higher weight than services that are merely graph-adjacent but have never correlated). This turns a static topology into a probabilistic estimate — a real algorithmic contribution you can whiteboard in an interview.
- Sliding-window statistical anomaly detection (rolling z-score, not just static thresholds)
- Automatic incident deduplication/correlation (avoid opening 10 incidents for one root cause)
- Runbook automation — known failure signatures trigger scripted mock remediations automatically
- A **chaos/demo generator service** that injects synthetic failures into dummy services so the whole platform is self-demoing without needing real production traffic — great for a live interview demo

---

## 4. Microservices Architecture

| # | Service | Responsibility | Owns Data | Comm |
|---|---|---|---|---|
| 1 | **API Gateway** (Spring Cloud Gateway) | Routing, JWT validation, per-route rate limiting | none | — |
| 2 | **Auth Service** | Users, roles, JWT issuance | Postgres: users/roles | sync (login only) |
| 3 | **Service Registry / Dependency Graph Service** | Register services + edges; blast-radius query API | Postgres (adjacency list; Neo4j in advanced phase) | sync REST (queried) |
| 4 | **Telemetry Ingestion Service** | Accepts heartbeats/metrics from services | stateless | publishes to Kafka |
| 5 | **Anomaly Detection Service** | Rolling-window stats, emits signals | Redis (window state) | consumes/produces Kafka |
| 6 | **Incident Orchestration Service** | Correlates signals, opens/updates incidents, computes severity | Postgres: incidents | consumes Kafka; sync call to #3; produces Kafka |
| 7 | **Escalation & Notification Service** | On-call schedules, escalation timers, multi-channel notify | Postgres: schedules, notification log | consumes Kafka; Redis timers |
| 8 | **War Room Service** | Real-time chat + timeline per incident | Postgres: timeline/messages | WebSocket (STOMP) + Kafka |
| 9 | **Runbook Automation Service** | Matches incident signatures to remediation scripts | Postgres: runbooks | consumes Kafka |
| 10 | **Postmortem Service** | Aggregates timeline + graph snapshot into a report | Postgres/MinIO: reports | consumes Kafka |
| 11 | **Chaos/Demo Generator** | Simulates dummy services + injects synthetic failures | none | REST + Kafka |

**Sync vs Async, and why:**
- **Sync (REST/OpenFeign):** Incident Orchestration → Dependency Graph Service, because it needs an immediate blast-radius answer to set severity. Protected by a Resilience4j circuit breaker with a graceful fallback ("blast radius unknown") so a slow graph service never blocks incident creation.
- **Async (Kafka):** everything downstream of "a signal or incident happened" — Anomaly Detection → Incident Orchestration → {Escalation, War Room, Runbook Automation, Postmortem}. This is deliberate: none of these consumers should be able to slow down or break incident creation, and each should be independently scalable and replaceable. This is a **hybrid orchestration/choreography** design — the interesting architectural decision to defend in interviews.

---

## 5. System Design

### Request flow (end-to-end trace of one incident)
1. A service agent (or the chaos generator) pushes a heartbeat via `Nginx → API Gateway → Telemetry Ingestion Service`.
2. Ingestion stamps and publishes to Kafka topic `metrics.raw`, partitioned by `serviceId` (preserves per-service ordering, enables parallelism).
3. Anomaly Detection consumes the stream, maintains a Redis-backed rolling z-score window; after N consecutive breaches, emits `signal.detected`.
4. Incident Orchestration consumes the signal, dedupes against open incidents (correlation key = `serviceId + time window`), synchronously calls the Dependency Graph Service for blast radius, computes severity, writes the Incident row, and publishes `incident.created`.
5. Escalation Service notifies the on-call engineer and starts an escalation timer; if unacknowledged, it escalates automatically.
6. War Room Service broadcasts the new incident and every subsequent event over WebSocket to anyone watching the dashboard.
7. Runbook Automation checks for a matching known signature and may auto-remediate, posting the result back as a timeline event.
8. On resolution, Postmortem Service assembles the full timeline + graph snapshot into a report.

### API Gateway vs Nginx (deliberate split)
- **Nginx**: outer edge — TLS termination, static frontend hosting, gzip, and load balancing across multiple Gateway container replicas.
- **Spring Cloud Gateway**: inner, application-aware layer — JWT validation, service routing, per-client rate limiting, request/response shaping.

This separation is a common real-world pattern and a natural interview talking point.

### Database choices
- **Database-per-service** (Postgres) to keep services independently deployable and avoid a shared-schema bottleneck.
- Dependency graph starts as a **Postgres adjacency list with a recursive CTE** for blast-radius traversal (MVP — keeps infra simple), with **migration to Neo4j** as a deliberate advanced-phase upgrade once you want to demonstrate genuine graph-DB tradeoffs (this progression is itself a great interview story).
- Cross-service views (e.g., "Incident Detail" combining Incident + Graph + Timeline data) are composed via API composition initially, with a note on CQRS-style materialized views as the scaling path.

### Caching, load balancing, messaging, failure handling
- **Redis** caches short-TTL blast-radius query results, holds anomaly sliding windows, and backs escalation timers.
- **Kafka** is the durability/replay backbone — a crashed consumer resumes from its last committed offset; dead-letter topics catch poison messages.
- **Idempotency**: unique constraint on the incident correlation key prevents duplicate incidents from redelivered messages.
- **WebSocket scaling**: multiple War Room instances relay broadcasts through Kafka/Redis pub-sub rather than relying on sticky sessions — necessary once you run more than one instance.

### Scalability & bottlenecks
- Telemetry ingestion is the highest-throughput path → scale horizontally, partition Kafka by `serviceId`.
- Anomaly Detection scales with more consumer instances, bounded by partition count (a concrete sizing tradeoff to discuss).
- Dependency Graph Service is read-heavy → Redis cache in front, read replicas as a stated scaling path.
- Postgres-per-service avoids single-DB contention but introduces eventual consistency — the tradeoff you should be ready to explain.

---

## 6. Tech Stack

- **Core**: Spring Boot 3.x, Java 21, Spring MVC (Spring WebFlux for Telemetry Ingestion as an optional advanced enhancement)
- **Gateway**: Spring Cloud Gateway
- **Data**: PostgreSQL (Spring Data JPA) per service; Neo4j for the graph in the advanced phase
- **Messaging**: Apache Kafka (KRaft mode, no Zookeeper), Spring Kafka
- **Caching/state**: Redis
- **Real-time**: Spring WebSocket + STOMP
- **Resilience**: Resilience4j (circuit breaker, retry, rate limiter)
- **Auth**: Spring Security + JWT (jjwt)
- **Observability**: Micrometer + Prometheus + Grafana; structured JSON logs (+Loki optional)
- **Testing**: JUnit 5, Testcontainers (Postgres/Kafka), WireMock
- **Docs**: OpenAPI/Swagger per service
- **Frontend**: simple React or Thymeleaf/HTMX dashboard (not the focus — keep it light)

This is intentionally not enterprise-bloated: no Kubernetes, no service mesh, no Zookeeper — just enough to prove real distributed-systems understanding.

---

## 7. DevOps Basics

**Docker**
- Every service gets a multi-stage Dockerfile (Maven build stage → slim JRE runtime stage).
- `docker-compose.yml` spins up the whole system — all services, Kafka, Postgres instances, Redis, Nginx, and optionally Prometheus/Grafana — with one command. This is your local "production-like" environment and your demo environment.
- No Kubernetes: stated explicitly as a scope decision, with K8s mentioned as a natural next step (shows maturity without overreaching).

**Jenkins**
- A `Jenkinsfile` per service (or a shared pipeline library) with stages: **Checkout → Build & Unit Test (Maven) → Static Analysis (Checkstyle/SpotBugs, optional) → Build Docker Image → Push to Docker Hub/local registry → Deploy** (`docker-compose pull && up -d` on a single VM or local host).
- Triggered by a GitHub webhook on push to `main`.
- Deliberately not full GitOps/blue-green — just enough to demonstrate CI/CD fundamentals: automated build, test gate, containerization, automated deploy.

**Nginx**
- Sits at the edge: TLS termination (self-signed locally, Let's Encrypt if deployed to a real domain), serves the static frontend build, reverse-proxies `/api/*` to the API Gateway.
- Can load-balance across multiple Gateway container replicas via an `upstream` block — your one concrete load-balancing demo.
- Adds gzip and basic security headers.

---

## 8. Resume Value

What this project signals, and what an interviewer will actually latch onto:
- **"Microservices" that means something**: 11 real service boundaries with justified data ownership, not a monolith split into folders.
- **Event-driven architecture**: Kafka producer/consumer patterns, partitioning, dead-letter handling, idempotency — these are the exact things interviewers probe for in "tell me about a distributed system you built" questions.
- **A genuine algorithm**: the confidence-weighted blast-radius graph traversal is something you can whiteboard, unlike a typical CRUD feature.
- **Resilience patterns**: circuit breakers, graceful degradation, dedup — proves you've thought about failure, not just the happy path.
- **Real-time systems**: WebSocket fan-out at scale is a legitimately hard problem interviewers respect.
- **Full-stack DevOps literacy**: Docker Compose, Jenkins CI/CD, Nginx — without pretending you're running a 50-node Kubernetes cluster you never actually operated.
- **A strong narrative**: "I built the triage tool that today's incident tools don't quite offer" is a much better 60-second pitch than "I built a Spring Boot CRUD app."

---

## 9. Build Plan

**Phase 0 — Skeleton (few days)**
Repo structure, Docker Compose with Postgres/Kafka/Redis/Nginx running, empty Spring Boot services with health checks.

**Phase 1 — MVP vertical slice**
Auth (basic JWT) → Service Registry (Postgres adjacency list) → Telemetry Ingestion (plain REST) → Anomaly Detection (simple threshold, no Redis yet) → Incident Orchestration (basic blast radius via recursive CTE) → Notification (log/email via Mailhog) → War Room as a polling REST endpoint (no WebSocket yet). Goal: one incident can be created and seen end-to-end through Gateway + Nginx + Docker Compose.

**Phase 2 — Make it event-driven and real-time**
Introduce Kafka as the backbone between all services; add Redis sliding-window anomaly detection; upgrade War Room to WebSocket; build the Escalation Service with real timers and multi-tier escalation; add Resilience4j circuit breaker on the sync graph call; add Runbook Automation; add the Chaos/Demo Generator so the system is self-demoing.

**Phase 3 — Depth and polish**
Postmortem generator; migrate the graph to Neo4j and implement the confidence-decay + historical co-occurrence blast-radius scoring; Micrometer/Prometheus/Grafana dashboards across all services; Jenkins CI/CD pipeline; Nginx TLS + load-balanced Gateway replicas; outbox pattern for reliable event publishing; Testcontainers integration tests; polish the dashboard UI; record a demo video for your portfolio.

**Phase 4 — Stretch (optional)**
SLA/error-budget service, multi-tenant orgs, a stated (not necessarily implemented) Kubernetes migration path, upgrading anomaly detection with a lightweight seasonal/statistical model.

This is realistic for one person or a two-person team across a semester if you treat Phase 1 as non-negotiable and treat Phase 3/4 items as "as much as time allows."

---

## 10. Interview Talking Points (top tradeoffs to have ready)

1. **Choreography vs orchestration** — why the graph lookup is the one synchronous call in an otherwise async system, and how the circuit breaker protects against it.
2. **Database-per-service vs shared DB** — the consistency cost you accepted, and how the Incident Detail view is composed across services.
3. **At-least-once Kafka delivery + idempotency** — why exactly-once wasn't chosen, and how the correlation key prevents duplicate incidents.
4. **Postgres adjacency list → Neo4j migration** — your flagship tradeoff: know exactly when a recursive CTE stops being "good enough" and a graph DB earns its operational cost.
5. **WebSocket horizontal scaling** — sticky sessions vs pub/sub relay, and why you picked the latter.
6. **Nginx vs API Gateway** — infra-level vs application-level concerns, and why both exist.
7. **Where the system bottlenecks under load** — telemetry ingestion throughput and Kafka partition-count sizing.
8. **Graceful degradation** — what happens to incident creation if the Dependency Graph Service is down.
9. **Why no Kubernetes** — an explicit, defensible scope decision rather than an oversight.

---

## Final Answer

**Project Title:** **BlastRadius — Event-Driven Microservices Incident Command Platform**

**Summary:** BlastRadius is a microservices-based incident command platform, built with Spring Boot, that ingests service health telemetry, models a live weighted dependency graph, and uses a confidence-decayed graph-propagation algorithm combined with historical incident co-occurrence to predict which services are likely impacted when one fails. It automatically opens incidents, escalates to on-call engineers, coordinates a real-time collaborative "war room" over WebSockets, triggers automated runbook remediation, and generates postmortems — all wired together with Kafka for event-driven communication, Redis for caching and timers, Resilience4j for fault tolerance, and a practical DevOps setup of Docker Compose, Jenkins CI/CD, and Nginx as the reverse proxy/load balancer.

**Resume Bullet:** *Designed and built BlastRadius, an event-driven microservices platform (Spring Boot, Kafka, Redis, Postgres/Neo4j) that models live service-dependency graphs to predict incident blast radius, automate on-call escalation and remediation, and coordinate real-time collaborative incident response — containerized with Docker and deployed via a Jenkins CI/CD pipeline behind Nginx.*
