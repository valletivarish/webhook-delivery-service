package com.varish.webhooks.delivery;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.varish.webhooks.common.LiveUpdates;
import com.varish.webhooks.endpoint.Endpoint;
import com.varish.webhooks.endpoint.EndpointRepository;
import com.varish.webhooks.event.EventMessage;

/**
 * Turns one event into one delivery per subscribed endpoint. Kafka gives at-least-once
 * delivery, so the same event can arrive here twice; the unique (event_id, endpoint_id)
 * constraint makes the second insert a no-op.
 */
@Component
public class FanOutConsumer {

    private final EndpointRepository endpoints;
    private final DeliveryRepository deliveries;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final LiveUpdates liveUpdates;

    public FanOutConsumer(EndpointRepository endpoints, DeliveryRepository deliveries, JdbcTemplate jdbc,
            ObjectMapper mapper, LiveUpdates liveUpdates) {
        this.endpoints = endpoints;
        this.deliveries = deliveries;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.liveUpdates = liveUpdates;
    }

    @KafkaListener(topics = "${webhooks.topic}")
    public void onEvent(String message) throws Exception {
        EventMessage event = mapper.readValue(message, EventMessage.class);
        for (Endpoint endpoint : endpoints.findByActiveTrue()) {
            if (!endpoint.wants(event.type())) {
                continue;
            }
            UUID id = UUID.randomUUID();
            int inserted = jdbc.update("""
                    insert into deliveries (id, event_id, endpoint_id, status, next_attempt_at, created_at, updated_at)
                    values (?, ?, ?, 'PENDING', now(), now(), now())
                    on conflict (event_id, endpoint_id) do nothing
                    """, id, event.id(), endpoint.getId());
            if (inserted == 1) {
                deliveries.findView(id).ifPresent(view -> liveUpdates.send("delivery", view));
            }
        }
    }
}
