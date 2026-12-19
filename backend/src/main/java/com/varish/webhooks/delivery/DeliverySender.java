package com.varish.webhooks.delivery;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.varish.webhooks.WebhookProperties;
import com.varish.webhooks.endpoint.Endpoint;

@Component
public class DeliverySender {

    private static final int MAX_STORED_BODY = 1000;

    private final HttpClient http;
    private final WebhookProperties props;

    public DeliverySender(HttpClient http, WebhookProperties props) {
        this.http = http;
        this.props = props;
    }

    public AttemptResult send(Endpoint endpoint, String eventId, String body) {
        long timestamp = Instant.now().getEpochSecond();
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint.getUrl()))
                .timeout(props.requestTimeout())
                .header("Content-Type", "application/json")
                .header("User-Agent", "webhook-delivery-service/0.1")
                .header("Webhook-Id", eventId)
                .header("Webhook-Timestamp", String.valueOf(timestamp))
                .header("Webhook-Signature", Signatures.sign(endpoint.getSecret(), eventId, timestamp, body))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        long start = System.nanoTime();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int code = response.statusCode();
            String error = code >= 200 && code < 300 ? null : "HTTP " + code;
            return new AttemptResult(code, millisSince(start), error, truncate(response.body()));
        } catch (HttpTimeoutException e) {
            return new AttemptResult(null, millisSince(start), "Timed out after " + props.requestTimeout().toSeconds() + "s", null);
        } catch (IOException e) {
            return new AttemptResult(null, millisSince(start), e.getClass().getSimpleName() + ": " + e.getMessage(), null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AttemptResult(null, millisSince(start), "Interrupted during shutdown", null);
        }
    }

    private static long millisSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private static String truncate(String s) {
        return s == null || s.length() <= MAX_STORED_BODY ? s : s.substring(0, MAX_STORED_BODY);
    }
}
