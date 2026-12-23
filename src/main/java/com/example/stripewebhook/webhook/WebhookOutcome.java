package com.example.stripewebhook.webhook;

public enum WebhookOutcome {
    PROCESSED,
    /** We have already handled this event ID. Nothing was changed. */
    DUPLICATE,
    /** An event type we do not use. */
    IGNORED,
    /** A payment with no matching order. Reconciliation will report it. */
    UNMATCHED
}
