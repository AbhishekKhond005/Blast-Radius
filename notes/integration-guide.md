# BlastRadius — Integration Guide

> How to connect your own services to BlastRadius and use it to monitor, alert, and contain incident blast radius across your infrastructure.

---

## Table of Contents

1. [What BlastRadius Does For You](#1-what-blastradius-does-for-you)
2. [Integration Overview](#2-integration-overview)
3. [Quickstart: Integrate a Single Service in 5 Minutes](#3-quickstart-integrate-a-single-service-in-5-minutes)
4. [Telemetry API Reference](#4-telemetry-api-reference)
5. [Registering Services & Dependencies](#5-registering-services--dependencies)
6. [Setting Up SLOs & Error Budgets](#6-setting-up-slos--error-budgets)
7. [Webhook & Callback Integration](#7-webhook--callback-integration)
8. [On-Call Schedules & Escalation Policies](#8-on-call-schedules--escalation-policies)
9. [Runbook Automation Integration](#9-runbook-automation-integration)
10. [Consuming Incident Webhooks from External Systems](#10-consuming-incident-webhooks-from-external-systems)
11. [Multi-Team / Multi-Org Setup](#11-multi-team--multi-org-setup)
12. [Integration Patterns](#12-integration-patterns)
13. [Troubleshooting](#13-troubleshooting)

---

## 1. What BlastRadius Does For You

BlastRadius solves three core problems for any service-oriented system:

### Problem 1: "Is my service healthy?"
→ BlastRadius ingests telemetry and detects anomalies using **both** static thresholds and **seasonal/statistical models** that adapt to your traffic patterns.

### Problem 2: "If this service fails, what else breaks?"
→ BlastRadius maintains a **live dependency graph** of your services and computes a **confidence-scored blast radius** when an incident occurs — so you know exactly which teams to wake up.

### Problem 3: "Are we meeting our reliability goals?"
→ BlastRadius tracks **SLOs and error budgets** in real time, giving you an objective measure of when to slow down feature releases and focus on reliability.

---

## 2. Integration Overview

There are **four levels** of integration, each adding more value:

| Level | What You Get | Effort |
|-------|-------------|--------|
| **1. Telemetry Only** | Anomaly detection + incident creation + email alerts | 5 min per service |
| **2. + Dependency Graph** | Blast radius computation + dependency visualization | 15 min per service |
| **3. + SLOs & Runbooks** | Error budget tracking + automated remediation | 30 min |
| **4. + War Room & Postmortems** | Real-time collaboration + auto-generated reports | 10 min |

### Architecture diagram for integration

```
┌─────────────────────────────────────────────────────────────────┐
│                    Your Infrastructure                          │
│                                                                 │
│  ┌──────────┐   ┌──────────┐   ┌──────────┐   ┌──────────┐    │
│  │ Service A │   │ Service B │   │ Service C │   │ Service D │   │
│  └────┬─────┘   └────┬─────┘   └────┬─────┘   └────┬─────┘    │
│       │               │              │               │          │
│       └───────────────┴──────┬───────┴───────────────┘          │
│                              │                                   │
│                     HTTP POST /api/telemetry/metrics              │
│                              │                                   │
└──────────────────────────────┼───────────────────────────────────┘
                               │
                               ▼
                    ┌─────────────────────┐
                    │     BlastRadius      │
                    │  (Docker Compose)    │
                    │                      │
                    │  Detects anomaly     │
                    │  Computes blast      │
                    │  radius              │
                    │  Creates incident    │
                    │  Escalates to on-call│
                    │  Tracks error budget │
                    └─────────────────────┘
```

---

## 3. Quickstart: Integrate a Single Service in 5 Minutes

### Prerequisites

- BlastRadius is running (see the main README for setup)
- Your service can make HTTP POST requests

### Step 1: Register your service

```bash
curl -X POST http://localhost:8080/api/services \
  -H "Authorization: Bearer <your-jwt-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "my-payment-service",
    "description": "Handles payment processing",
    "owner": "payments-team"
  }'
```

### Step 2: Send telemetry

Have your service send a heartbeat/metric every 15-60 seconds:

```bash
curl -X POST http://localhost:8080/api/telemetry/metrics \
  -H "Authorization: Bearer <your-jwt-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "serviceName": "my-payment-service",
    "responseTimeMs": 150,
    "statusCode": 200,
    "cpuUsage": 0.45,
    "memoryUsage": 0.62,
    "timestamp": 1712345678000
  }'
```

### Step 3: That's it!

BlastRadius will now:
- ✅ Detect anomalies (e.g., response time spikes, 5xx errors)
- ✅ Create incidents automatically
- ✅ Send email alerts via MailHog
- ✅ Track error budgets

### Step 4 (optional): Log into the dashboard

Open `http://localhost` in your browser. You'll see:
- Service health status
- Active incidents
- Dependency graph visualization

---

## 4. Telemetry API Reference

### `POST /api/telemetry/metrics`

Submit a single health metric for a service.

**Request body:**

```json
{
  "serviceName": "my-payment-service",
  "responseTimeMs": 150,
  "statusCode": 200,
  "cpuUsage": 0.45,
  "memoryUsage": 0.62,
  "timestamp": 1712345678000
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `serviceName` | string | **yes** | Must match a registered service name |
| `responseTimeMs` | integer | yes | Response time in milliseconds |
| `statusCode` | integer | yes | HTTP status code (200, 404, 500, etc.) |
| `cpuUsage` | number | yes | CPU usage as a fraction (0.0 - 1.0) |
| `memoryUsage` | number | yes | Memory usage as a fraction (0.0 - 1.0) |
| `timestamp` | long | no | Epoch millis (defaults to server time if omitted) |

**Response:**
```json
{
  "status": "accepted",
  "timestamp": 1712345678000
}
```

### Rate Limiting

- There is no hard rate limit on telemetry ingestion
- Recommended: send a heartbeat every **15-30 seconds** per service
- The anomaly detection sliding window covers 5 minutes, so gaps of >5 minutes will reset the burst counter

### Test with the Chaos Generator

BlastRadius includes a built-in Chaos/Demo Generator that simulates traffic and failures. You can use it to verify your integration:

```bash
# Trigger a simulated incident
curl -X POST http://localhost:8090/api/chaos/simulate \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "my-payment-service", "failureType": "latency_spike", "durationSeconds": 60}'
```

---

## 5. Registering Services & Dependencies

### Service Catalog API

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/services` | Register a new service |
| `GET` | `/api/services` | List all services |
| `GET` | `/api/services/{id}` | Get service details |
| `GET` | `/api/services/by-name/{name}` | Get by name |
| `PUT` | `/api/services/{id}` | Update service |
| `PATCH` | `/api/services/{id}/status?status=UP` | Update status |
| `DELETE` | `/api/services/{id}` | Remove service |

### Registering a Service

```bash
curl -X POST http://localhost:8080/api/services \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "checkout-service",
    "description": "Shopping cart checkout",
    "owner": "store-front-team",
    "orgId": 1
  }'
```

### Declaring Dependencies

This is how BlastRadius builds its dependency graph. Tell it which services your service depends on:

```bash
curl -X POST http://localhost:8080/api/dependencies \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "serviceId": 1,
    "dependencyId": 2,
    "type": "SYNC"        # SYNC or ASYNC
  }'
```

**Interpretation**: Service 1 (`checkout-service`) **depends on** Service 2 (`payment-service`).

You can also set a **weight** for the dependency (used in blast radius confidence scoring):

```bash
curl -X POST http://localhost:8080/api/dependencies \
  -H "Content-Type: application/json" \
  -d '{
    "serviceId": 1,
    "dependencyId": 2,
    "type": "SYNC",
    "weight": 0.9
  }'
```

### Viewing the Graph

```
GET /api/blast-radius/{serviceId}?maxDepth=3
```

Returns the estimated blast radius for a given service.

### Mapping a Real-World Architecture

Consider a typical e-commerce system:

```
                   ┌──────────────┐
                   │  API Gateway  │
                   └──────┬───────┘
                          │
          ┌───────────────┼───────────────┐
          │               │               │
    ┌─────▼─────┐  ┌─────▼─────┐  ┌─────▼─────┐
    │   Auth     │  │  Product  │  │   Cart     │
    │  Service   │  │  Service  │  │  Service   │
    └───────────┘  └─────┬─────┘  └─────┬─────┘
                         │              │
                    ┌────▼────┐    ┌────▼────┐
                    │  Order   │    │Payment  │
                    │ Service  │◄───│ Service │
                    └────┬────┘    └─────────┘
                         │
                    ┌────▼────┐
                    │Shipment │
                    │ Service │
                    └─────────┘
```

You would register these dependencies as:

```bash
# API Gateway → Auth, Product, Cart
curl -X POST ... -d '{"serviceId": 1, "dependencyId": 2, "type": "SYNC"}'
curl -X POST ... -d '{"serviceId": 1, "dependencyId": 3, "type": "SYNC"}'
curl -X POST ... -d '{"serviceId": 1, "dependencyId": 4, "type": "SYNC"}'

# Cart → Order
curl -X POST ... -d '{"serviceId": 4, "dependencyId": 5, "type": "SYNC"}'

# Order → Payment, Shipment
curl -X POST ... -d '{"serviceId": 5, "dependencyId": 6, "type": "SYNC"}'
curl -X POST ... -d '{"serviceId": 5, "dependencyId": 7, "type": "SYNC"}'

# Payment → (no downstream deps)
```

Now, when **Payment Service** fails, BlastRadius will estimate that **Order Service** (direct) and **Cart Service** (transitive via Order) are affected with decreasing confidence.

---

## 6. Setting Up SLOs & Error Budgets

### Define an SLO

```bash
curl -X POST http://localhost:8080/api/sla/objectives \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "serviceName": "my-payment-service",
    "targetAvailability": 0.999,
    "windowDays": 30,
    "owner": "payments-team"
  }'
```

This means: "99.9% availability over a 30-day rolling window."

### How Error Budgets Work

- **Total budget**: `window_days × 86400 × (1 - target_availability)` seconds of allowed downtime
- For 99.9% over 30 days: **2,592 seconds** (~43 minutes) of allowed downtime
- Each telemetry metric with status >= 500 or excessive response time consumes from the budget
- When budget reaches 0%, the SLO is at risk

### View Budget Status

```bash
# Latest snapshot
curl -H "Authorization: Bearer <token>" \
  http://localhost:8080/api/sla/budget/my-payment-service

# History
curl -H "Authorization: Bearer <token>" \
  http://localhost:8080/api/sla/budget/my-payment-service/history
```

### Interpreting the Budget

```json
{
  "serviceName": "my-payment-service",
  "totalBudgetSeconds": 2592.0,
  "consumedSeconds": 145.3,
  "remainingPercent": 94.4,
  "violationCount": 87,
  "totalRequests": 15000,
  "snapshotTime": "2026-07-24T10:00:00Z",
  "windowStart": "2026-06-24T10:00:00Z",
  "windowEnd": "2026-07-24T10:00:00Z"
}
```

- **94.4% remaining** → Healthy
- **< 20% remaining** → At risk, consider slowing down deployments
- **0% remaining** → SLO breach, all hands on deck

---

## 7. Webhook & Callback Integration

BlastRadius can push incident events to your own services via webhooks.

### Outgoing Webhooks (Phase 3+ feature)

When incidents are created, updated, or resolved, an HTTP POST is sent to registered webhook URLs:

```bash
POST /api/webhooks/register
{
  "url": "https://hooks.slack.com/services/...",
  "events": ["incident.created", "incident.resolved"],
  "secret": "your-webhook-secret"
}
```

Payload format:

```json
{
  "event": "incident.created",
  "incidentId": "42",
  "title": "High latency on payment-service",
  "severity": 2,
  "affectedService": "payment-service",
  "blastRadius": {
    "totalAffected": 3,
    "services": ["order-service", "cart-service"]
  },
  "timestamp": "2026-07-24T10:00:00Z"
}
```

### Incoming Webhooks (for external alert systems)

You can also have external monitoring systems (Datadog, New Relic, Prometheus Alertmanager) create incidents in BlastRadius:

```bash
POST /api/incidents
{
  "title": "Alert from Datadog: payment-service CPU > 90%",
  "description": "CPU has been above 90% for 5 minutes",
  "severity": 2,
  "affectedService": "payment-service",
  "correlationKey": "datadog-alert-12345",
  "computeBlastRadius": true
}
```

---

## 8. On-Call Schedules & Escalation Policies

### Configuring Escalation

Define who gets notified and when, through the Escalation Notification Service:

```
HTTP POST /api/notifications/escalation-policies
```

The escalation system uses Redis timers:

| Tier | Delay | Action |
|------|-------|--------|
| **Tier 1** | 0 min (immediate) | Email primary on-call |
| **Tier 2** | 5 min (if unacknowledged) | Email secondary |
| **Tier 3** | 15 min (if unacknowledged) | Email all + escalate to manager |

To acknowledge an incident (stops escalation):

```bash
POST /api/incidents/{id}/acknowledge
```

---

## 9. Runbook Automation Integration

### What is a Runbook?

A runbook is a predefined set of automated remediation steps that BlastRadius executes when a specific type of incident occurs.

### Creating a Runbook

```bash
POST /api/runbooks
{
  "name": "Restart Payment Service",
  "triggerPattern": "payment-service.*",
  "steps": [
    {"action": "LOG", "message": "Attempting to restart payment-service"},
    {"action": "HTTP", "url": "http://payment-service:3000/actuator/restart", "method": "POST"},
    {"action": "WAIT", "durationMs": 5000},
    {"action": "HTTP", "url": "http://payment-service:3000/health", "method": "GET"},
    {"action": "CONDITION", "if": "response.status == 200",
     "then": [{"action": "LOG", "message": "Restart successful"}],
     "else": [{"action": "LOG", "message": "Restart failed, escalating"}]}
  ]
}
```

### Triggering Runbooks Manually

```bash
POST /api/runbooks/{id}/execute
```

### Currently Supported Runbook Actions

| Action | Description |
|--------|-------------|
| `LOG` | Log a message to the incident timeline |
| `HTTP` | Make an HTTP request (GET/POST/PUT/DELETE) |
| `WAIT` | Pause execution for N milliseconds |
| `CONDITION` | Conditional branching based on previous step result |
| `PUBLISH` | Publish an event to Kafka |
| `NOTIFY` | Send a notification to a channel |

---

## 10. Consuming Incident Webhooks from External Systems

BlastRadius produces Kafka events that external systems can consume if they have access to the Kafka broker.

### Kafka Topic Access

| Topic | What You Get |
|-------|-------------|
| `incident.created` | New incident opened |
| `incident.updated` | Incident status changed |
| `incident.resolved` | Incident resolved |
| `signal.detected` | Anomaly signal fired |
| `notification.send` | Notification sent |

Example consumer (Python):

```python
from kafka import KafkaConsumer
import json

consumer = KafkaConsumer(
    'incident.created',
    bootstrap_servers='localhost:9092',
    group_id='my-external-consumer',
    value_deserializer=lambda m: json.loads(m.decode('utf-8'))
)

for msg in consumer:
    incident = msg.value
    print(f"New incident: {incident['title']} (severity: {incident['severity']})")
    # Forward to PagerDuty, Slack, Teams, etc.
```

### Forwarding to PagerDuty / Opsgenie

```python
import requests
from kafka import KafkaConsumer
import json

PD_ROUTING_KEY = "your-pagerduty-routing-key"

consumer = KafkaConsumer(
    'incident.created',
    bootstrap_servers='localhost:9092',
    group_id='pagerduty-forwarder',
    value_deserializer=lambda m: json.loads(m.decode('utf-8'))
)

for msg in consumer:
    inc = msg.value
    payload = {
        "routing_key": PD_ROUTING_KEY,
        "event_action": "trigger",
        "payload": {
            "summary": inc['title'],
            "severity": "critical" if inc['severity'] <= 2 else "warning",
            "source": inc.get('affectedService', 'unknown'),
            "custom_details": inc
        }
    }
    requests.post("https://events.pagerduty.com/v2/enqueue", json=payload)
```

---

## 11. Multi-Team / Multi-Org Setup

### Creating Organizations

Orgs are useful when BlastRadius is used across multiple teams or clients.

```bash
# Create an org
curl -X POST http://localhost:8080/api/auth/orgs \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "payments-team",
    "description": "Payment processing team",
    "ownerEmail": "payments-lead@company.com"
  }'

# Register a user with the org
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "alice",
    "password": "securepass123",
    "email": "alice@company.com",
    "orgName": "payments-team"
  }'
```

### Org-Scoped Queries

All services and incidents can be filtered by org:

```bash
# Get only services for org 1
GET /api/services?orgId=1

# Get only incidents for org 1
GET /api/incidents?orgId=1
```

Users with `ADMIN` role in an org can manage all resources in that org. Users with `USER` role can only manage resources they created.

---

## 12. Integration Patterns

### Pattern 1: Agent-Based (Recommended)

Deploy a small telemetry agent alongside each of your services. The agent:
1. Reads health metrics from the service (via health endpoint, JMX, or log tailing)
2. Formats them as BlastRadius telemetry payloads
3. POSTs them to BlastRadius every 15 seconds

```python
# Example agent (Python)
import requests, time, psutil
from flask import Flask

app = Flask(__name__)

def send_metrics(service_name, response_time, status_code):
    requests.post(
        "http://blastradius:8080/api/telemetry/metrics",
        json={
            "serviceName": service_name,
            "responseTimeMs": response_time,
            "statusCode": status_code,
            "cpuUsage": psutil.cpu_percent() / 100,
            "memoryUsage": psutil.virtual_memory().percent / 100
        }
    )

@app.route("/health")
def health():
    send_metrics("my-service", 5, 200)
    return "OK", 200

if __name__ == "__main__":
    app.run(port=5000)
```

### Pattern 2: Sidecar Container

Run a BlastRadius telemetry sidecar alongside each service container in the same Docker Compose service or pod. The sidecar proxies health checks and forwards metrics.

### Pattern 3: Service Mesh Integration

If you use a service mesh (Istio, Linkerd), you can configure telemetry exports to be forwarded to BlastRadius's telemetry ingestion endpoint instead of (or in addition to) the mesh's own telemetry system.

### Pattern 4: Proxy / Gateway Hook

If all your services sit behind a shared API gateway or reverse proxy, you can add a logging/telemetry plugin that forwards metrics to BlastRadius for every request. This gives you blanket coverage without modifying individual services.

#### Nginx + BlastRadius example

Add an nginx `log_by_lua_block` or use the `post_action` directive to mirror requests to BlastRadius:

```nginx
location /api/ {
    proxy_pass http://backend;

    # Mirror request info to BlastRadius telemetry
    post_action @blastradius;
}

location @blastradius {
    internal;
    proxy_method POST;
    proxy_set_body '{
        "serviceName": "backend",
        "responseTimeMs": $request_time,
        "statusCode": $status,
        "cpuUsage": 0,
        "memoryUsage": 0
    }';
    proxy_pass http://blastradius:8080/api/telemetry/metrics;
}
```

---

## 13. Troubleshooting

### My telemetry isn't creating incidents

1. **Check the service is registered**: `GET /api/services/by-name/my-service` should return a 200
2. **Check the anomaly detection logs**: `docker compose logs anomaly-detection`
3. **Check Kafka connectivity**: `docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic metrics.raw --from-beginning --max-messages 5`
4. **Verify the metric values**: A response time of 200ms won't trigger the threshold (needs >2000ms for static, or >2.5σ for statistical)

### My incident was created but no one was notified

1. Check MailHog UI at `http://localhost:8025` for emails
2. Check escalation service logs: `docker compose logs escalation-notification`
3. Verify the incident was acknowledged (acknowledgment stops escalation)

### The blast radius seems wrong

1. Check your dependency graph: `GET /api/dependencies?serviceId=X`
2. Verify the dependency direction: `serviceId` depends on `dependencyId`
3. Check if Neo4j is running: `docker compose ps neo4j`
4. The system falls back to Postgres CTE if Neo4j is down

### Error budget isn't updating

1. Check the SLO is defined: `GET /api/sla/objectives/my-service`
2. Verify metrics are flowing to `metrics.raw` topic
3. Check SLA service logs: `docker compose logs sla-error-budget`
4. Manually trigger recalculation: `POST /api/sla/budget/my-service/recalculate`

### Common errors

| Error | Likely Cause | Fix |
|-------|-------------|-----|
| `401 Unauthorized` | Missing/invalid JWT | Get a token via `/api/auth/login` |
| `400 Bad Request` | Missing `serviceName` in payload | Check telemetry payload format |
| `503 Service Unavailable` | Circuit breaker open | Service Registry is down; check its health |
| Empty incident list | No incidents match the filter | Omit `?status=` or `?orgId=` to see all |

---

## Appendix: Environment Variables for Integration

If you customize your BlastRadius deployment:

| Variable | Default | Description |
|----------|---------|-------------|
| `TELEMETRY_ENDPOINT` | `http://localhost:8080/api/telemetry/metrics` | Where to send telemetry |
| `AUTH_ENDPOINT` | `http://localhost:8080/api/auth/login` | Where to get JWT tokens |
| `API_KEY` | (none) | Alternative to JWT for service-to-service auth |
| `HEARTBEAT_INTERVAL` | 15s | Recommended telemetry interval |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | For direct Kafka consumers |
