# Tomato Live — Order Dispatch & Live Tracking Backend

Backend service for **Tomato Live**, built with **Java 17, Spring Boot 3, MySQL 8, Redis (GEO + Streams), Spring Security (JWT), and Server-Sent Events (SSE)**.

## Features
- **M1 Auth & Roles**: JWT authentication with `CUSTOMER`, `RESTAURANT`, `RIDER`, `ADMIN` roles, Jakarta Bean Validation, and unified `ApiError` responses.
- **M2 Order State Machine & Idempotency**: `POST /api/orders` with `Idempotency-Key` header; legal transitions (`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED` / `CANCELLED`).
- **M3 Rider Locations**: `POST /api/riders/{id}/location` stored in Redis GEO (`riders:geo`); riders silent for >60s are marked offline.
- **M4 Async Dispatch**: `READY` orders are enqueued to Redis Streams (`dispatch:orders`). A background worker offers orders to the nearest eligible rider (30s TTL). Acceptance uses MySQL `PESSIMISTIC_WRITE` row locks to prevent double assignment and enforce rider capacity.
- **M5 Live Tracking & ETA**: `GET /api/orders/{id}/track` (SSE) streams rider coordinates, order status, and Haversine-based ETA.
- **M6 Payment Webhook**: `POST /api/payments/webhook` verifies `X-Signature` (`t=<ts>,v1=<hmac-sha256>`) against `whsec_aiopen_r2_test`, enforces a 300s replay window, and deduplicates by `eventId`.
- **M7 AI Support**: `POST /api/support/ask` answers using real order/rider data and classifies delays (`NO_RIDER_AVAILABLE`, `PREPARATION_DELAY`, `RIDER_DELAYED`, `ON_TIME`).
- **Eval Hooks**: `POST /api/eval/actors` (enabled via `EVAL_ACTORS_ENABLED=true`).

## Quick Start (Docker)
```bash
docker compose up --build
```
- API Base URL: `http://localhost:8080`
- OpenAPI / Swagger UI: `http://localhost:8080/docs`

## Environment Variables
See `.env.example` for all configuration options:
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `REDIS_HOST`, `REDIS_PORT`
- `JWT_SECRET`, `JWT_EXPIRATION_MS`
- `PAYMENT_WEBHOOK_SECRET` (set to `whsec_aiopen_r2_test` for evaluation)
- `EVAL_ACTORS_ENABLED` (`true` for evaluation)
