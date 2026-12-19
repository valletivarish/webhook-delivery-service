# webhook-delivery-service

If your app has to send webhooks to customers, it's harder than one HTTP call. Their server is down for an hour, it times out, it returns 500, or it gets the same event twice. This service takes that off your app. You send it an event once and it delivers it to every subscribed URL, retries with backoff, signs each request, and keeps anything that keeps failing so you can replay it later.

It comes with a small React dashboard that shows deliveries as they happen.

![Live overview](docs/1-overview-live.jpg)

<details>
<summary>More screenshots</summary>

A failing delivery being retried on its schedule (30s, 2m, 10m, 30m...):

![Delivery retries](docs/3-delivery-retries.jpg)

![Deliveries](docs/2-deliveries.jpg)

![Endpoints](docs/4-endpoints.jpg)

</details>

## Running it

You need Docker.

```bash
docker compose up --build
```

- Dashboard: http://localhost:3002
- API: http://localhost:8081 (Swagger UI at `/swagger-ui.html`, metrics at `/actuator/prometheus`)

To see retries without setting up a server, add an endpoint pointing at the built-in test receiver: `http://localhost:8081/demo/receiver/ok`, `/flaky`, `/fail` or `/slow`. The Endpoints page has shortcuts for these. Then send an event from the Send event page or with curl:

```bash
curl -X POST localhost:8081/api/events \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: order-1042' \
  -d '{"type":"order.created","data":{"orderId":1042}}'
```

Send it again with the same key and you get `200` with the original event id instead of a second event.

## How it works

```
POST /api/events
   -> events + outbox row (same Postgres transaction)
   -> OutboxRelay publishes to Kafka (topic webhook-events)
   -> FanOutConsumer creates one delivery per subscribed endpoint
   -> DeliveryWorker sends the HTTP requests, records every attempt, schedules retries
```

A few decisions worth explaining:

**Outbox instead of publishing to Kafka from the API.** If the API saved the event and then published, a crash in between would lose the message; publishing first and then failing the insert would send an event that doesn't exist. Writing the outbox row in the same transaction as the event and publishing it afterwards avoids both. The relay uses `FOR UPDATE SKIP LOCKED`, so several instances can run it at the same time.

**At-least-once, made safe.** The relay can publish a row twice (if it crashes after sending but before marking it published), and Kafka can redeliver to the consumer. The `unique (event_id, endpoint_id)` constraint with `ON CONFLICT DO NOTHING` means a repeated message doesn't create a second delivery.

**Claiming work with a lease.** The worker claims due deliveries by pushing `next_attempt_at` two minutes ahead in one `UPDATE ... WHERE id IN (SELECT ... FOR UPDATE SKIP LOCKED)`. Other instances skip those rows. If an instance dies mid-request, the lease runs out and someone else picks the delivery up. I tested this by restarting the container while retries were pending.

**Retries.** 30s, 2m, 10m, 30m, 1h, 3h, 6h, 12h, each with up to 10% jitter so a receiver coming back from an outage doesn't get every queued retry in the same second. After the last one the delivery is marked `DEAD`. You can replay one delivery, or all dead deliveries for an endpoint once the receiver is fixed.

**Signatures.** Each request has `Webhook-Id`, `Webhook-Timestamp` and `Webhook-Signature: v1=<hex>`, an HMAC-SHA256 of `id.timestamp.body` with the endpoint's secret. The timestamp lets the receiver reject old replayed requests. Verification uses a constant-time compare.

**Virtual threads for the HTTP calls.** Each delivery runs on its own virtual thread (Java 21), so a slow receiver only ties up its own cheap thread.

## Tests

```bash
cd backend && mvn verify
```

- Unit tests for the retry schedule, the "dead after the last retry" rule, and the HMAC (checked against `openssl` output).
- One end-to-end test with Postgres in Testcontainers and an embedded Kafka broker. It goes through the API, outbox, Kafka, fan-out and HTTP against a receiver that fails the first request. It checks that the delivery succeeds on the retry, that the duplicate idempotency key didn't create a second event, and that both requests carried a valid signature.

If Testcontainers can't find Docker on macOS, run with `DOCKER_HOST=unix:///var/run/docker.sock`.

## What I'd add next

- API keys or OAuth on the API. Right now it's meant to sit behind a gateway inside your network.
- Blocking private IP ranges for endpoint URLs (SSRF). It's off for now so the demo receiver on localhost works.
- Live updates only reach browsers connected to the same instance. With several instances I'd fan them out through Redis pub/sub.
- No ordering guarantee per endpoint. Receivers should use `Webhook-Id` and the event's `createdAt`.

## Stack

Java 21, Spring Boot 3.5, Spring Data JPA, PostgreSQL, Flyway, Apache Kafka, Micrometer/Prometheus, springdoc OpenAPI, JUnit 5, Testcontainers, React 18 with Vite, Docker Compose, GitHub Actions.
