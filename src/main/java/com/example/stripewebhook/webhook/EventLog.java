package com.example.stripewebhook.webhook;

public interface EventLog {
    /** Claims an event. Returns false if this event ID has been claimed before. */
    boolean claim(StripeEvent event);

    void recordOutcome(String eventId, WebhookOutcome outcome);
}
