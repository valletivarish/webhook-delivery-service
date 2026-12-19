# Order Fulfillment Platform

Event-driven microservices for an e-commerce order flow: order → inventory → payment → shipping, kept consistent across services without distributed transactions.

> Status: in progress.

## Architecture (planned)

```
            ┌──────────────┐   order.created    ┌──────────────────┐
 client ──▶ │ order-service│ ─────────────────▶ │ inventory-service│
            └──────┬───────┘                    └────────┬─────────┘
                   ▲          Kafka (saga events)        │ stock.reserved
                   │                                     ▼
            ┌──────┴───────┐   payment.completed ┌──────────────────┐
            │notification- │ ◀────────────────── │ payment-service  │
            │   service    │                     └────────┬─────────┘
            └──────────────┘                              ▼
                                                 ┌──────────────────┐
                                                 │ shipping-service │
                                                 └──────────────────┘
```

## Key engineering problems

- **Saga (choreography)** with compensating actions when any step fails
- **Transactional outbox** so DB writes and Kafka events never diverge
- **Idempotent consumers and APIs** (idempotency keys, deduplication)
- **Resilience**: retries, circuit breakers, dead-letter topics (Resilience4j)
- **Observability**: distributed tracing across services (OpenTelemetry → Grafana)

## Stack

Java 21 · Spring Boot 3 · Apache Kafka · PostgreSQL · Flyway · Redis · Resilience4j · Docker Compose · Kubernetes · OpenTelemetry · Prometheus · Grafana · JUnit 5 · Testcontainers · GitHub Actions
