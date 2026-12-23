package com.example.stripewebhook.domain;

public enum OrderStatus {
    PENDING,
    PAYMENT_FAILED,
    PAID,
    PARTIALLY_REFUNDED,
    REFUNDED,
    /** Money arrived, but not the amount or currency we asked for. A person must look at it. */
    NEEDS_REVIEW
}
