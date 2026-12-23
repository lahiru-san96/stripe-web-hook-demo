package com.example.stripewebhook.webhook;

import com.example.stripewebhook.domain.PaymentFact;
import java.time.Instant;

/** The few fields we need. {@code fact} is null for event types we do not handle. */
public record StripeEvent(String id, String type, Instant created, String paymentIntentId, PaymentFact fact) {
}
