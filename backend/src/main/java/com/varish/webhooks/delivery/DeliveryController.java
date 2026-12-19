package com.varish.webhooks.delivery;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.varish.webhooks.common.LiveUpdates;
import com.varish.webhooks.common.NotFoundException;
import com.varish.webhooks.event.EventRepository;

@RestController
@RequestMapping("/api")
public class DeliveryController {

    public record PageResponse<T>(List<T> items, int page, int size, long total) {
        static <T> PageResponse<T> of(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
        }
    }

    public record DeliveryDetail(DeliveryView delivery, JsonNode payload, List<DeliveryAttempt> attempts) {
    }

    public record Stats(Map<String, Long> byStatus, long eventsLast24h, long attemptsLast24h,
            Double successRateLast24h, Double avgDurationMsLast24h) {
    }

    private final DeliveryRepository deliveries;
    private final DeliveryAttemptRepository attempts;
    private final EventRepository events;
    private final JdbcTemplate jdbc;
    private final LiveUpdates liveUpdates;

    public DeliveryController(DeliveryRepository deliveries, DeliveryAttemptRepository attempts,
            EventRepository events, JdbcTemplate jdbc, LiveUpdates liveUpdates) {
        this.deliveries = deliveries;
        this.attempts = attempts;
        this.events = events;
        this.jdbc = jdbc;
        this.liveUpdates = liveUpdates;
    }

    @GetMapping("/deliveries")
    public PageResponse<DeliveryView> list(@RequestParam(required = false) DeliveryStatus status,
            @RequestParam(required = false) UUID endpointId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100));
        return PageResponse.of(deliveries.search(status, endpointId, pageable));
    }

    @GetMapping("/deliveries/{id}")
    public DeliveryDetail get(@PathVariable UUID id) {
        DeliveryView view = findView(id);
        JsonNode payload = events.findById(view.eventId()).map(e -> e.getPayload()).orElse(null);
        return new DeliveryDetail(view, payload, attempts.findByDeliveryIdOrderByAttemptedAtAsc(id));
    }

    @PostMapping("/deliveries/{id}/replay")
    public DeliveryView replay(@PathVariable UUID id) {
        replayOne(id);
        DeliveryView view = findView(id);
        liveUpdates.send("delivery", view);
        return view;
    }

    /** After a receiver fixes an outage they usually want everything that died during it resent. */
    @PostMapping("/endpoints/{endpointId}/replay-dead")
    @Transactional
    public Map<String, Integer> replayDead(@PathVariable UUID endpointId) {
        return Map.of("replayed", deliveries.replayDead(endpointId));
    }

    @GetMapping("/stats")
    public Stats stats() {
        Map<String, Long> byStatus = new java.util.LinkedHashMap<>();
        for (DeliveryStatus s : DeliveryStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        jdbc.query("select status, count(*) from deliveries group by status",
                rs -> { byStatus.put(rs.getString(1), rs.getLong(2)); });

        long eventsLast24h = jdbc.queryForObject(
                "select count(*) from events where created_at > now() - interval '24 hours'", Long.class);
        return jdbc.queryForObject("""
                select count(*),
                       avg(case when status_code between 200 and 299 then 1.0 else 0.0 end)::float8,
                       avg(duration_ms)::float8
                from delivery_attempts where attempted_at > now() - interval '24 hours'
                """, (rs, i) -> new Stats(byStatus, eventsLast24h, rs.getLong(1),
                        rs.getObject(2, Double.class), rs.getObject(3, Double.class)));
    }

    private void replayOne(UUID id) {
        Delivery delivery = deliveries.findById(id)
                .orElseThrow(() -> new NotFoundException("Delivery " + id + " not found"));
        delivery.replay(Instant.now());
        deliveries.save(delivery);
    }

    private DeliveryView findView(UUID id) {
        return deliveries.findView(id).orElseThrow(() -> new NotFoundException("Delivery " + id + " not found"));
    }
}
