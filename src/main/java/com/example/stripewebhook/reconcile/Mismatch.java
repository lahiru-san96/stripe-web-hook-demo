package com.example.stripewebhook.reconcile;

public record Mismatch(Type type, String paymentIntentId, String orderReference, String detail) {

    public enum Type {
        /** Stripe took money, but no order has this payment. */
        NO_ORDER,
        /** Our order shows money that Stripe has no record of. */
        NOT_IN_STRIPE,
        /** Stripe took money, but our order shows none: usually a missed webhook. */
        PAYMENT_NOT_RECORDED,
        PAID_AMOUNT_DIFFERS,
        REFUND_DIFFERS,
        CURRENCY_DIFFERS,
        /** The same payment appears twice in the Stripe list, so the list itself needs checking. */
        REPEATED_IN_STRIPE_LIST
    }
}
