package com.varish.webhooks.demo;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A fake subscriber so the retry behaviour can be tried without setting up a real server.
 * Point an endpoint at http://localhost:8081/demo/receiver/{ok|fail|flaky|slow}.
 * Turned off with DEMO_RECEIVER=false.
 */
@RestController
@RequestMapping("/demo/receiver")
@ConditionalOnProperty(name = "webhooks.demo-receiver", havingValue = "true")
public class DemoReceiverController {

    public record Received(Instant at, String mode, String webhookId, String signature, String body, int responded) {
    }

    private final Deque<Received> recent = new ArrayDeque<>();

    @PostMapping("/{mode}")
    public ResponseEntity<Map<String, String>> receive(@PathVariable String mode, @RequestBody String body,
            @RequestHeader(name = "Webhook-Id", required = false) String webhookId,
            @RequestHeader(name = "Webhook-Signature", required = false) String signature) throws InterruptedException {
        int status = switch (mode) {
            case "fail" -> 500;
            case "flaky" -> ThreadLocalRandom.current().nextBoolean() ? 200 : 503;
            case "slow" -> {
                Thread.sleep(15_000); // longer than the sender's 10s timeout
                yield 200;
            }
            default -> 200;
        };
        synchronized (recent) {
            recent.addFirst(new Received(Instant.now(), mode, webhookId, signature, body, status));
            if (recent.size() > 50) {
                recent.removeLast();
            }
        }
        return ResponseEntity.status(status).body(Map.of("mode", mode));
    }

    @GetMapping("/requests")
    public List<Received> requests() {
        synchronized (recent) {
            return List.copyOf(recent);
        }
    }
}
