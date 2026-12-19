package com.varish.webhooks.endpoint;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EndpointRepository extends JpaRepository<Endpoint, UUID> {

    List<Endpoint> findByActiveTrue();

    List<Endpoint> findAllByOrderByCreatedAtDesc();
}
