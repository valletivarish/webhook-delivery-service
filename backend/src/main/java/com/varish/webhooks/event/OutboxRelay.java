package com.varish.webhooks.event;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.varish.webhooks.WebhookProperties;

/**
 * Moves outbox rows to Kafka. SKIP LOCKED lets several instances run this at once without
 * publishing the same row twice. If Kafka is down the transaction rolls back and the rows are
 * picked up on the next run, so a message can be published more than once but never lost.
 * The consumer is idempotent to cope with that.
 */
@Component
public class OutboxRelay {

    private record Row(long id, UUID eventId) {
    }

    private final JdbcTemplate jdbc;
    private final EventRepository events;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    private final WebhookProperties props;

    public OutboxRelay(JdbcTemplate jdbc, EventRepository events, KafkaTemplate<String, String> kafka,
            ObjectMapper mapper, WebhookProperties props) {
        this.jdbc = jdbc;
        this.events = events;
        this.kafka = kafka;
        this.mapper = mapper;
        this.props = props;
    }

    @Scheduled(fixedDelay = 500)
    @Transactional
    public void publishPending() throws Exception {
        List<Row> rows = jdbc.query("""
                select id, event_id from outbox
                where published_at is null
                order by id
                limit ?
                for update skip locked
                """, (rs, i) -> new Row(rs.getLong("id"), rs.getObject("event_id", UUID.class)), props.batchSize());
        if (rows.isEmpty()) {
            return;
        }

        List<CompletableFuture<?>> sends = new ArrayList<>();
        for (Row row : rows) {
            Event event = events.findById(row.eventId()).orElseThrow();
            sends.add(kafka.send(props.topic(), event.getId().toString(), toJson(event)));
        }
        CompletableFuture.allOf(sends.toArray(CompletableFuture[]::new)).get(10, TimeUnit.SECONDS);

        jdbc.batchUpdate("update outbox set published_at = now() where id = ?",
                rows.stream().map(r -> new Object[] {r.id()}).toList());
    }

    private String toJson(Event event) throws JsonProcessingException {
        return mapper.writeValueAsString(EventMessage.from(event));
    }
}
