package com.varish.webhooks.event;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

/** What goes on the Kafka topic, and also the exact JSON body subscribers receive. */
public record EventMessage(UUID id, String type, JsonNode data, Instant createdAt) {

    public static EventMessage from(Event event) {
        return new EventMessage(event.getId(), event.getType(), event.getPayload(), event.getCreatedAt());
    }
}
