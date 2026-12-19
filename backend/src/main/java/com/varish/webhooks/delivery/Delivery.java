package com.varish.webhooks.delivery;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "deliveries")
public class Delivery {

    @Id
    private UUID id;
    private UUID eventId;
    private UUID endpointId;

    @Enumerated(EnumType.STRING)
    private DeliveryStatus status;

    private int attemptCount;
    private Instant nextAttemptAt;
    private Integer lastStatusCode;
    private String lastError;
    private Instant createdAt;
    private Instant updatedAt;

    protected Delivery() {
    }

    void recordAttempt(AttemptResult result, RetryPolicy retryPolicy, Instant now) {
        attemptCount++;
        lastStatusCode = result.statusCode();
        lastError = result.error();
        updatedAt = now;
        if (result.succeeded()) {
            status = DeliveryStatus.SUCCEEDED;
            nextAttemptAt = null;
            return;
        }
        retryPolicy.delayAfter(attemptCount).ifPresentOrElse(
                delay -> nextAttemptAt = now.plus(delay),
                () -> {
                    status = DeliveryStatus.DEAD;
                    nextAttemptAt = null;
                });
    }

    /** Starts the full retry schedule again. Earlier attempts stay in the history. */
    void replay(Instant now) {
        if (status == DeliveryStatus.PENDING) {
            throw new IllegalStateException("Delivery " + id + " is still being retried");
        }
        status = DeliveryStatus.PENDING;
        attemptCount = 0;
        nextAttemptAt = now;
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getEventId() { return eventId; }
    public UUID getEndpointId() { return endpointId; }
    public DeliveryStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Integer getLastStatusCode() { return lastStatusCode; }
    public String getLastError() { return lastError; }
}
