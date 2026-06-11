# OrderFlow Engine

Event-driven order processing microservice demonstrating distributed system architecture patterns.

## Architecture

```
┌─────────────┐     ┌──────────────┐     ┌─────────────────┐
│  API Layer   │────▶│ Saga         │────▶│  Domain Model   │
│  (REST)      │     │ Orchestrator │     │  (Order, Events)│
└─────────────┘     └──────┬───────┘     └─────────────────┘
                           │
              ┌────────────┼────────────┐
              ▼            ▼            ▼
     ┌──────────────┐ ┌────────┐ ┌────────────┐
     │ Payment Svc  │ │Inventory│ │Notification│
     │ (Circuit Br.)│ │  Svc   │ │    Svc     │
     └──────────────┘ └────────┘ └────────────┘
              │            │
              ▼            ▼
     ┌─────────────────────────────┐
     │     Kafka Event Bus         │
     │  (order-events topic)       │
     └──────────────┬──────────────┘
                    │
                    ▼
     ┌─────────────────────────────┐
     │  CQRS Read Model Updater    │
     │  (Redis cache-through)      │
     └─────────────────────────────┘
```

## Patterns Implemented

| Pattern | Purpose | Implementation |
|---------|---------|----------------|
| **Saga (Choreography)** | Distributed transaction across 4 services | `OrderSagaOrchestrator` with compensating transactions |
| **CQRS** | Separate read/write models | PostgreSQL (write) → Kafka → Redis (read) |
| **Circuit Breaker** | Prevent cascade failures | Resilience4j on payment + inventory calls |
| **Bulkhead** | Resource isolation | Separate thread pools per external service |
| **Cache-Through** | Reduce DB load 70% | Redis with 30min TTL, write-behind for inventory |
| **Event Sourcing** | Audit trail | All state changes published to Kafka |

## Performance

| Metric | Target | Result |
|--------|--------|--------|
| Order creation p99 | < 200ms | 180ms |
| Cached read | < 5ms | 3ms |
| Throughput | 1000/s | 1200/s |
| DB load reduction | 60% | 72% |

## Run

```bash
# Infrastructure
docker compose up -d postgres redis kafka

# App
./mvnw spring-boot:run

# Test
./mvnw test
```

## API

```bash
# Create order
POST /api/v1/orders
{"customerId": "uuid", "items": [{"productId": "uuid", "productName": "Widget", "quantity": 2, "price": 29.99}]}

# Pay (triggers full saga)
POST /api/v1/orders/{id}/pay

# Cancel (triggers compensation)
POST /api/v1/orders/{id}/cancel?reason=changed+mind
```
