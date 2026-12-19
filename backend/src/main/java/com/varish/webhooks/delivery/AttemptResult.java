package com.varish.webhooks.delivery;

/** statusCode is null when we never got a response (timeout, connection refused, DNS...). */
public record AttemptResult(Integer statusCode, long durationMs, String error, String responseBody) {

    public boolean succeeded() {
        return statusCode != null && statusCode >= 200 && statusCode < 300;
    }
}
