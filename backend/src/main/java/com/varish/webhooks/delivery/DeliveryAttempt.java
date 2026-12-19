package com.varish.webhooks.delivery;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "delivery_attempts")
public class DeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private UUID deliveryId;
    private Instant attemptedAt;
    private Integer statusCode;
    private long durationMs;
    private String error;
    private String responseBody;

    protected DeliveryAttempt() {
    }

    DeliveryAttempt(UUID deliveryId, Instant attemptedAt, AttemptResult result) {
        this.deliveryId = deliveryId;
        this.attemptedAt = attemptedAt;
        this.statusCode = result.statusCode();
        this.durationMs = result.durationMs();
        this.error = result.error();
        this.responseBody = result.responseBody();
    }

    public Long getId() { return id; }
    public Instant getAttemptedAt() { return attemptedAt; }
    public Integer getStatusCode() { return statusCode; }
    public long getDurationMs() { return durationMs; }
    public String getError() { return error; }
    public String getResponseBody() { return responseBody; }
}
