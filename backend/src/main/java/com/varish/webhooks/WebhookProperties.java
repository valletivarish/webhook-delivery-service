package com.varish.webhooks;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("webhooks")
public record WebhookProperties(
        String topic,
        Duration requestTimeout,
        int batchSize,
        List<Duration> retryDelays,
        List<String> corsOrigins) {
}
