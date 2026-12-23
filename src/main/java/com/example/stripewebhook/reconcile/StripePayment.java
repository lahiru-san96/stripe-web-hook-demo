package com.example.stripewebhook.reconcile;

/** One payment as Stripe records it. Amounts are in the currency's smallest unit. */
public record StripePayment(String paymentIntentId, long paidMinor, long refundedMinor, String currency) {
}
