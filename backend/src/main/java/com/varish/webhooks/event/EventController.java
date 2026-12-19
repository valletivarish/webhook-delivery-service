package com.varish.webhooks.event;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/events")
public class EventController {

    public record SendEvent(@NotBlank @Size(max = 255) String type, @NotNull JsonNode data) {
    }

    public record EventAccepted(UUID id, boolean duplicate) {
    }

    private final EventService service;

    public EventController(EventService service) {
        this.service = service;
    }

    /** Returns 202 for a new event and 200 when the Idempotency-Key was already used. */
    @PostMapping
    public ResponseEntity<EventAccepted> send(@Valid @RequestBody SendEvent req,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 255) String idempotencyKey) {
        var accepted = service.accept(req.type(), req.data(), idempotencyKey);
        HttpStatus status = accepted.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(new EventAccepted(accepted.event().getId(), accepted.duplicate()));
    }
}
