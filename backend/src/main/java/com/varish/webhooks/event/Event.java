package com.varish.webhooks.event;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "events")
public class Event {

    @Id
    private UUID id;
    private String type;

    @JdbcTypeCode(SqlTypes.JSON)
    private JsonNode payload;

    private String idempotencyKey;
    private Instant createdAt;

    protected Event() {
    }

    public Event(String type, JsonNode payload, String idempotencyKey) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.payload = payload;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getType() { return type; }
    public JsonNode getPayload() { return payload; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getCreatedAt() { return createdAt; }
}
