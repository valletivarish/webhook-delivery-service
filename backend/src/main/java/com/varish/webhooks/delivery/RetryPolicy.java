package com.varish.webhooks.delivery;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Component;

import com.varish.webhooks.WebhookProperties;

@Component
public class RetryPolicy {

    private final List<Duration> delays;

    public RetryPolicy(WebhookProperties props) {
        this.delays = List.copyOf(props.retryDelays());
    }

    /**
     * How long to wait after the given failed attempt (1-based), or empty when we should give up.
     * Adds up to 10% jitter so a receiver that comes back after an outage isn't hit by every
     * queued retry in the same second.
     */
    public Optional<Duration> delayAfter(int failedAttempts) {
        if (failedAttempts > delays.size()) {
            return Optional.empty();
        }
        Duration base = delays.get(failedAttempts - 1);
        long jitterMillis = (long) (base.toMillis() * 0.1 * ThreadLocalRandom.current().nextDouble());
        return Optional.of(base.plusMillis(jitterMillis));
    }

    public int maxAttempts() {
        return delays.size() + 1;
    }
}
