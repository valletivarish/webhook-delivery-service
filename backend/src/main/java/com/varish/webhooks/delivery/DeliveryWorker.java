package com.varish.webhooks.delivery;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.varish.webhooks.WebhookProperties;
import com.varish.webhooks.common.LiveUpdates;
import com.varish.webhooks.endpoint.Endpoint;
import com.varish.webhooks.endpoint.EndpointRepository;
import com.varish.webhooks.event.Event;
import com.varish.webhooks.event.EventMessage;
import com.varish.webhooks.event.EventRepository;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Component
public class DeliveryWorker {

    private static final Logger log = LoggerFactory.getLogger(DeliveryWorker.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final DeliveryRepository deliveries;
    private final DeliveryAttemptRepository attempts;
    private final EndpointRepository endpoints;
    private final EventRepository events;
    private final DeliverySender sender;
    private final RetryPolicy retryPolicy;
    private final LiveUpdates liveUpdates;
    private final ObjectMapper mapper;
    private final WebhookProperties props;
    private final MeterRegistry meters;

    public DeliveryWorker(JdbcTemplate jdbc, TransactionTemplate tx, DeliveryRepository deliveries,
            DeliveryAttemptRepository attempts, EndpointRepository endpoints, EventRepository events,
            DeliverySender sender, RetryPolicy retryPolicy, LiveUpdates liveUpdates, ObjectMapper mapper,
            WebhookProperties props, MeterRegistry meters) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.deliveries = deliveries;
        this.attempts = attempts;
        this.endpoints = endpoints;
        this.events = events;
        this.sender = sender;
        this.retryPolicy = retryPolicy;
        this.liveUpdates = liveUpdates;
        this.mapper = mapper;
        this.props = props;
        this.meters = meters;
    }

    @Scheduled(fixedDelay = 1000)
    public void deliverDue() {
        List<UUID> due = claimDue();
        // One virtual thread per HTTP call: a slow receiver only blocks its own thread.
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (UUID id : due) {
                executor.submit(() -> deliver(id));
            }
        }
    }

    /**
     * Claims a batch by pushing next_attempt_at two minutes out (a lease). Other instances skip
     * these rows; if this instance dies mid-request the lease runs out and someone else retries.
     */
    List<UUID> claimDue() {
        return jdbc.queryForList("""
                update deliveries set next_attempt_at = now() + interval '2 minutes'
                where id in (
                    select id from deliveries
                    where status = 'PENDING' and next_attempt_at <= now()
                    order by next_attempt_at
                    limit ?
                    for update skip locked)
                returning id
                """, UUID.class, props.batchSize());
    }

    void deliver(UUID deliveryId) {
        try {
            Delivery delivery = deliveries.findById(deliveryId).orElse(null);
            if (delivery == null) {
                return; // endpoint was deleted in the meantime
            }
            Endpoint endpoint = endpoints.findById(delivery.getEndpointId()).orElseThrow();
            if (!endpoint.isActive()) {
                return; // paused endpoint: the lease expires and we look again later
            }
            Event event = events.findById(delivery.getEventId()).orElseThrow();
            String body = mapper.writeValueAsString(EventMessage.from(event));

            AttemptResult result = sender.send(endpoint, event.getId().toString(), body);
            Timer.builder("webhook.delivery.duration").register(meters)
                    .record(java.time.Duration.ofMillis(result.durationMs()));

            tx.executeWithoutResult(status -> {
                Instant now = Instant.now();
                Delivery fresh = deliveries.findById(deliveryId).orElseThrow();
                fresh.recordAttempt(result, retryPolicy, now);
                attempts.save(new DeliveryAttempt(deliveryId, now, result));
                meters.counter("webhook.deliveries", "result", outcome(fresh, result)).increment();
            });
            deliveries.findView(deliveryId).ifPresent(view -> liveUpdates.send("delivery", view));
        } catch (Exception e) {
            // Leave the row alone; the lease expires and it gets another go.
            log.error("Delivery {} failed unexpectedly", deliveryId, e);
        }
    }

    private static String outcome(Delivery delivery, AttemptResult result) {
        if (result.succeeded()) {
            return "success";
        }
        return delivery.getStatus() == DeliveryStatus.DEAD ? "dead" : "retry";
    }
}
