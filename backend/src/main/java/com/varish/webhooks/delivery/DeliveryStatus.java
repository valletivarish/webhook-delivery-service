package com.varish.webhooks.delivery;

public enum DeliveryStatus {
    PENDING,
    SUCCEEDED,
    /** Ran out of retries. Stays here until someone replays it. */
    DEAD
}
