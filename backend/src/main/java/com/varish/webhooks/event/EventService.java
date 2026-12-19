package com.varish.webhooks.event;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.JsonNode;

@Service
public class EventService {

    public record Accepted(Event event, boolean duplicate) {
    }

    private final EventRepository events;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public EventService(EventRepository events, JdbcTemplate jdbc, TransactionTemplate tx) {
        this.events = events;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    /**
     * Saves the event and its outbox row in one transaction. Nothing is sent to Kafka here:
     * if we published directly and the commit then failed (or the other way round) the two
     * would disagree. OutboxRelay does the publishing.
     */
    public Accepted accept(String type, JsonNode payload, String idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = events.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return new Accepted(existing.get(), true);
            }
        }
        try {
            Event saved = tx.execute(status -> {
                Event event = events.saveAndFlush(new Event(type, payload, idempotencyKey));
                jdbc.update("insert into outbox (event_id) values (?)", event.getId());
                return event;
            });
            return new Accepted(saved, false);
        } catch (DataIntegrityViolationException e) {
            // Two requests with the same key arrived together and the other one committed first.
            return new Accepted(events.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e), true);
        }
    }
}
