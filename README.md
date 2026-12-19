# webhook-delivery-service

Still building this one.

If your app needs to send webhooks to customers, you quickly find out it's harder than one HTTP call. Their server is down, it times out, it returns 500 for an hour, or it gets the same event twice and charges someone twice.

This service takes that off your hands. Your app sends it an event once, and it delivers it to every subscribed URL. It retries with backoff, signs each request so the receiver can check it came from you, and parks anything that keeps failing so you can look at it and replay it later.

How it works, roughly: the API saves the event and an outbox row in the same Postgres transaction. A relay publishes it to Kafka, and delivery workers pick it up and call the endpoints. Every attempt is recorded, so you can see exactly what was sent and what came back.

Planned stack: Java 21, Spring Boot 3, Kafka, Postgres, Flyway, Redis, Docker Compose, Testcontainers, GitHub Actions.
