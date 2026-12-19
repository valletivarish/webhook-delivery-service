package com.varish.webhooks.delivery;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    String VIEW = """
            select new com.varish.webhooks.delivery.DeliveryView(
                d.id, d.status, d.attemptCount, d.nextAttemptAt, d.lastStatusCode, d.lastError,
                d.createdAt, d.updatedAt, e.id, e.type, ep.id, ep.url)
            from Delivery d
            join Event e on e.id = d.eventId
            join Endpoint ep on ep.id = d.endpointId
            """;

    @Query(value = VIEW + """
            where (:status is null or d.status = :status)
              and (:endpointId is null or d.endpointId = :endpointId)
            order by d.createdAt desc
            """,
            countQuery = """
            select count(d) from Delivery d
            where (:status is null or d.status = :status)
              and (:endpointId is null or d.endpointId = :endpointId)
            """)
    Page<DeliveryView> search(DeliveryStatus status, UUID endpointId, Pageable pageable);

    @Query(VIEW + " where d.id = :id")
    Optional<DeliveryView> findView(UUID id);

    @Modifying
    @Query("""
            update Delivery d
            set d.status = com.varish.webhooks.delivery.DeliveryStatus.PENDING,
                d.attemptCount = 0, d.nextAttemptAt = CURRENT_TIMESTAMP, d.updatedAt = CURRENT_TIMESTAMP
            where d.endpointId = :endpointId and d.status = com.varish.webhooks.delivery.DeliveryStatus.DEAD
            """)
    int replayDead(UUID endpointId);
}
