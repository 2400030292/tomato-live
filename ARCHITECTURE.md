# Architecture — Tomato Live

## System Overview
1. **API Gateway (Spring Boot)**: Stateless JWT authentication, role-based access control (`@PreAuthorize`), and request validation.
2. **MySQL 8**: Source of truth for Users, Customers, Restaurants, Riders, Orders, RiderOffers, and PaymentEvents.
3. **Redis**:
   - **Redis GEO (`riders:geo`)**: Stores live rider coordinates for O(log N) nearest-rider queries.
   - **Redis Streams (`dispatch:orders`)**: Decouples HTTP requests from dispatch work.

## Key Walkthrough Questions

### 1. How do you prevent double assignment?
In `DispatchService.acceptOffer`, we open a `@Transactional` boundary and acquire `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) locks on:
1. `RiderOffer` — verifies `status == PENDING` and `now < expiresAt`.
2. `Order` — verifies `status == READY` and `rider == null`.
3. `Rider` — verifies `activeOrdersCount < capacity`.

Only one concurrent transaction can acquire these locks and transition the order/offer, guaranteeing zero double assignments and strict capacity enforcement.

### 2. What happens when a rider accepts after the 30-second timeout?
Every `RiderOffer` has an `expiresAt` timestamp (`createdAt + 30s`).
- `DispatchService.acceptOffer` checks `Instant.now().isAfter(offer.getExpiresAt())` and rejects late acceptances with `409 Conflict` while marking the offer `EXPIRED`.
- `OfferExpirationScheduler` runs every 5 seconds, marks expired `PENDING` offers as `EXPIRED`, and re-enqueues unassigned `READY` orders to `dispatch:orders` so the next nearest rider receives an offer.

### 3. How do location writes scale?
High-frequency rider pings (`POST /api/riders/{id}/location` every 5s) write coordinates directly to **Redis GEO** in memory rather than inserting location history rows into MySQL. A lightweight scheduled task marks riders silent for >60s offline and removes them from `riders:geo`.
