package com.varish.webhooks.delivery;

import java.time.Instant;
import java.util.UUID;

public record DeliveryView(
        UUID id,
        DeliveryStatus status,
        int attemptCount,
        Instant nextAttemptAt,
        Integer lastStatusCode,
        String lastError,
        Instant createdAt,
        Instant updatedAt,
        UUID eventId,
        String eventType,
        UUID endpointId,
        String endpointUrl) {
}
