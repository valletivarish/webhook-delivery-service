package com.varish.webhooks.endpoint;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "endpoints")
public class Endpoint {

    @Id
    private UUID id;
    private String url;
    private String description;
    private String eventTypes;
    private String secret;
    private boolean active;
    private Instant createdAt;

    protected Endpoint() {
    }

    public Endpoint(String url, String description, String eventTypes, String secret) {
        this.id = UUID.randomUUID();
        this.url = url;
        this.description = description;
        this.eventTypes = eventTypes == null || eventTypes.isBlank() ? "*" : eventTypes.replace(" ", "");
        this.secret = secret;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public boolean wants(String eventType) {
        return eventTypes.equals("*") || Arrays.asList(eventTypes.split(",")).contains(eventType);
    }

    public UUID getId() { return id; }
    public String getUrl() { return url; }
    public String getDescription() { return description; }
    public String getEventTypes() { return eventTypes; }
    public String getSecret() { return secret; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }

    public void setActive(boolean active) { this.active = active; }
    public void setSecret(String secret) { this.secret = secret; }
}
