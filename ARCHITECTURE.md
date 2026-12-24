# Tomato Live Architecture

## Overview
Spring Boot 3.4.5 (Java 21) backend backed by PostgreSQL and Redis.

## Key Flows
- Auth & RBAC: JWT roles (CUSTOMER, RESTAURANT, RIDER).
- Location store: Redis GEO + heartbeat/TTL staleness checks.
- Dispatch: Atomic conditional DB claim + offer expiry guard + SSE tracking.
- Webhooks: HMAC signature verification + event-ID idempotency.
- Support: Grounded Q&A restricted to persisted order/assignment state.

## Data Model & Trade-offs
- Document tables, unique constraints, and Redis key patterns here.

## Concurrency & Load Notes
- 100 riders / 300 orders target, duplicate-assignment count, late-accept status, p95 latency.
