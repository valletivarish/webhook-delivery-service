package com.varish.webhooks.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.varish.webhooks.WebhookProperties;

class RetryPolicyTest {

    private final RetryPolicy policy = new RetryPolicy(
            new WebhookProperties(null, null, 0, List.of(Duration.ofSeconds(30), Duration.ofMinutes(2)), null));

    @Test
    void waitsTheConfiguredDelayPlusAtMostTenPercentJitter() {
        Duration first = policy.delayAfter(1).orElseThrow();
        assertThat(first).isBetween(Duration.ofSeconds(30), Duration.ofSeconds(33));

        Duration second = policy.delayAfter(2).orElseThrow();
        assertThat(second).isBetween(Duration.ofMinutes(2), Duration.ofSeconds(132));
    }

    @Test
    void givesUpAfterTheLastDelay() {
        assertThat(policy.delayAfter(3)).isEmpty();
        assertThat(policy.maxAttempts()).isEqualTo(3);
    }

    @Test
    void deliveryGoesDeadOnlyAfterEveryRetryFailed() {
        Delivery delivery = new Delivery();
        delivery.replay(Instant.now()); // fresh delivery in PENDING state
        AttemptResult failure = new AttemptResult(500, 12, "HTTP 500", null);

        delivery.recordAttempt(failure, policy, Instant.now());
        delivery.recordAttempt(failure, policy, Instant.now());
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);

        delivery.recordAttempt(failure, policy, Instant.now());
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.DEAD);
        assertThat(delivery.getNextAttemptAt()).isNull();
        assertThat(delivery.getAttemptCount()).isEqualTo(3);
    }
}
