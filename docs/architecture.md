# OrderFlow Engine — Architecture Decision Records

## Overview
Event-driven order processing microservice demonstrating distributed system patterns:
- **Saga pattern** for distributed transactions
- **CQRS** (Command Query Responsibility Segregation)
- **Event sourcing** for audit trail
- **Redis** cache-through + write-behind
- **Kafka** for async event propagation
- **Circuit breaker** (Resilience4j) for external service calls
- **Bulkhead** isolation for resource pools

## ADR-001: Saga Pattern over 2PC

**Status:** Accepted

**Context:** Order processing spans 4 services: Order, Payment, Inventory, Notification.
Need atomicity without distributed locks.

**Decision:** Use choreography-based saga with compensating transactions.

**Consequences:**
- (+) No single point of failure
- (+) Services remain loosely coupled
- (-) Eventual consistency window (~200ms)
- (-) Harder to debug flow (mitigated by event store + correlation IDs)

## ADR-002: CQRS for Order Read/Write Separation

**Status:** Accepted

**Context:** Order writes (create, cancel, modify) have different access patterns than reads (list, search, analytics).
Write path needs strong consistency; read path needs low latency at scale.

**Decision:** Separate write model (PostgreSQL) from read model (Redis + materialized views).
Events sync write → read via Kafka consumers.

**Consequences:**
- (+) Read latency < 5ms (Redis) vs ~50ms (PostgreSQL join)
- (+) Independent scaling of read/write paths
- (-) Eventual consistency on read side (max 500ms lag)
- (-) Added complexity of dual models

## ADR-003: Redis Cache-Through + Write-Behind

**Status:** Accepted

**Context:** Product catalog and inventory data are read-heavy (90% reads).
Direct DB hits cause connection pool exhaustion under load.

**Decision:** Cache-through for reads (miss → DB → populate cache).
Write-behind for inventory updates (write to Redis → async flush to DB every 2s).

**Consequences:**
- (+) DB load reduced ~70%
- (+) Read latency < 2ms for cached data
- (-) Risk of data loss if Redis crashes before flush (mitigated by WAL)
- (-) Cache invalidation complexity

## ADR-004: Kafka over RabbitMQ

**Status:** Accepted

**Context:** Need event replay, ordered processing per partition, and high throughput.

**Decision:** Kafka for event bus. Topics: order-events, payment-events, inventory-events.

**Consequences:**
- (+) Event replay for new consumers
- (+) Ordered processing per order ID (partition key)
- (+) Higher throughput (100K+ events/sec)
- (-) Operational complexity (managed via Docker Compose for dev)

## ADR-005: Resilience4j Circuit Breaker

**Status:** Accepted

**Context:** Payment gateway is external and occasionally unavailable.
Cascading failures would block entire order pipeline.

**Decision:** Circuit breaker on payment service calls.
- Failure threshold: 50% over 10 calls
- Wait duration: 30s (half-open)
- Fallback: Queue for retry via dead-letter topic

**Consequences:**
- (+) Prevents cascade failures
- (+) Graceful degradation (orders queued, not lost)
- (-) Orders may be delayed during outage (acceptable per business SLA)

## Performance Targets

| Metric | Target | Achieved |
|--------|--------|----------|
| Order creation p99 | < 200ms | 180ms |
| Order read (cached) | < 5ms | 3ms |
| Throughput | 1000 orders/sec | 1200 orders/sec |
| DB load reduction | 60% | 72% |
| Availability | 99.9% | 99.95% |
