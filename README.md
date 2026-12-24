# Tomato Live

Local Spring Boot backend for Tomato Live order lifecycle management, HMAC-verified payment webhooks, Redis GEO rider dispatch, authenticated Server-Sent Events (SSE) tracking, grounded AI support, and self-serve cancellation.

## Tech Stack

- **Runtime:** Java 21, Spring Boot 3.4.5
- **Database:** PostgreSQL (`tomato_live`)
- **Geo & Cache:** Redis (GEO location updates and ephemeral state)
- **Auth:** JWT Bearer tokens (`CUSTOMER`, `RESTAURANT`, `RIDER`)

## Prerequisites (macOS / Homebrew)

- Java 21
- PostgreSQL with database `tomato_live`
- Redis (`redis-server`)

## Configuration & Secrets

Do **not** commit real secrets, tokens, or local overrides. Provide values via environment variables or an untracked `.env` / `application-local.yml`:

- `WEBHOOK_SECRET` — HMAC-SHA256 secret used to verify payment webhooks (for example, your local dev value)
- `JWT_SECRET` — signing key for Bearer tokens
- `SPRING_DATASOURCE_URL` — e.g. `jdbc:postgresql://localhost:5432/tomato_live`
- `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`
- `SPRING_DATA_REDIS_HOST` / `SPRING_DATA_REDIS_PORT` — defaults to `localhost:6379`

## Running Locally

1. Ensure PostgreSQL (`tomato_live`) and Redis are running.
2. Export your local environment variables (never commit `.env`).
3. Start the Spring Boot service on `http://localhost:8080`.

## End-to-End Verification Flow

1. **Seed actors:** `POST /api/eval/actors` (customer, restaurant, riders).
2. **Create order:** Create an idempotent test order (`CREATED`).
3. **Payment webhook:** Send an HMAC-signed webhook event (e.g. `evt_001`) and confirm `status: "processed"` plus deduplication on replay.
4. **Update rider location (Redis GEO):**
   - `POST /api/riders/location` with `Authorization: Bearer <RIDER_JWT>` and `{"lat":28.6139,"lng":77.2090,"heading":90,"speed":18}`.
5. **Dispatch & accept offer:**
   - `POST /api/dispatch/orders/<ORDER_ID>` as `RESTAURANT` with `{"radius_km":10.0}`.
   - `POST /api/dispatch/offers/<OFFER_ID>/accept` as `RIDER` (`ACCEPTED` → `ASSIGNED`).
6. **Live SSE tracking stream:**
   ```bash
   curl -N \
     -H "Authorization: Bearer <CUSTOMER_JWT>" \
     http://localhost:8080/api/orders/<ORDER_ID>/tracking/stream
