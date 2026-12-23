package com.example.stripewebhook.webhook;

import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEventLog implements EventLog {

    private final JdbcClient jdbc;

    JdbcEventLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * The primary key decides, not a "have we seen this?" query, which two simultaneous
     * deliveries could both pass. A second delivery waits here until the first commits
     * (then it is a duplicate) or rolls back (then it takes over).
     */
    @Override
    public boolean claim(StripeEvent event) {
        int inserted = jdbc.sql("""
                        INSERT INTO webhook_events (event_id, type, stripe_created_at, payment_intent_id)
                        VALUES (:id, :type, :created, :paymentIntentId)
                        ON CONFLICT (event_id) DO NOTHING
                        """)
                .param("id", event.id())
                .param("type", event.type())
                .param("created", event.created().atOffset(ZoneOffset.UTC))
                .param("paymentIntentId", event.paymentIntentId())
                .update();
        return inserted == 1;
    }

    @Override
    public void recordOutcome(String eventId, WebhookOutcome outcome) {
        jdbc.sql("UPDATE webhook_events SET outcome = :outcome WHERE event_id = :id")
                .param("outcome", outcome.name())
                .param("id", eventId)
                .update();
    }
}
