package com.varish.webhooks.endpoint;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.varish.webhooks.common.NotFoundException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/endpoints")
public class EndpointController {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EndpointRepository endpoints;

    public EndpointController(EndpointRepository endpoints) {
        this.endpoints = endpoints;
    }

    public record CreateEndpoint(
            @NotBlank @Pattern(regexp = "https?://.+", message = "must be an http or https URL") @Size(max = 2048) String url,
            @Size(max = 255) String description,
            @Size(max = 1024) String eventTypes) {
    }

    public record UpdateEndpoint(boolean active) {
    }

    @GetMapping
    public List<Endpoint> list() {
        return endpoints.findAllByOrderByCreatedAtDesc();
    }

    @GetMapping("/{id}")
    public Endpoint get(@PathVariable UUID id) {
        return find(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Endpoint create(@Valid @RequestBody CreateEndpoint req) {
        return endpoints.save(new Endpoint(req.url(), req.description(), req.eventTypes(), newSecret()));
    }

    @PatchMapping("/{id}")
    @Transactional
    public Endpoint update(@PathVariable UUID id, @RequestBody UpdateEndpoint req) {
        Endpoint endpoint = find(id);
        endpoint.setActive(req.active());
        return endpoint;
    }

    // Receivers verify with the secret, so rotating it means they need the new one straight away.
    @PostMapping("/{id}/rotate-secret")
    @Transactional
    public Endpoint rotateSecret(@PathVariable UUID id) {
        Endpoint endpoint = find(id);
        endpoint.setSecret(newSecret());
        return endpoint;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        endpoints.delete(find(id));
    }

    private Endpoint find(UUID id) {
        return endpoints.findById(id).orElseThrow(() -> new NotFoundException("Endpoint " + id + " not found"));
    }

    private static String newSecret() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
