# order-fulfillment-platform

Still building this one.

It's a set of small Spring Boot services that handle an online order from start to finish: order, inventory, payment, shipping and notifications. They talk to each other through Kafka instead of calling each other directly.

The part I actually care about is what happens when something fails halfway. If payment fails after stock is reserved, the stock has to be released again. I'm handling that with a saga, and using the outbox pattern so a service never saves to its database and then forgets to publish the event.

Planned stack: Java 21, Spring Boot 3, Kafka, Postgres, Redis, Resilience4j, Docker Compose, Testcontainers, GitHub Actions. Tracing with OpenTelemetry and Grafana once the basic flow works.
