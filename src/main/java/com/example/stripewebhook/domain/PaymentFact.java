package com.example.stripewebhook.domain;

/**
 * One thing a Stripe event tells us about a payment. Amounts are totals so far, in the
 * currency's smallest unit (cents), never increments.
 */
public record PaymentFact(long paidMinor, long refundedMinor, boolean failed, String currency) {

    public PaymentFact {
        if (paidMinor < 0 || refundedMinor < 0) {
            throw new IllegalArgumentException("Amounts cannot be negative");
        }
    }

    public static PaymentFact succeeded(long paidMinor, String currency) {
        return new PaymentFact(paidMinor, 0, false, currency);
    }

    public static PaymentFact failed(String currency) {
        return new PaymentFact(0, 0, true, currency);
    }

    public static PaymentFact refunded(long paidMinor, long totalRefundedMinor, String currency) {
        return new PaymentFact(paidMinor, totalRefundedMinor, false, currency);
    }
}
