package com.example.stripewebhook.domain;

/**
 * Everything we know about an order's payment.
 *
 * <p>Stripe does not guarantee event order. Instead of moving between statuses, each event is
 * merged into a set of facts (highest total seen, "has ever failed") and the status is worked
 * out from those facts. Merging gives the same answer in any order and however often an event
 * is repeated.
 */
public record PaymentState(
        long expectedMinor,
        String currency,
        long paidMinor,
        long refundedMinor,
        boolean failed,
        boolean currencyMismatch) {

    public static PaymentState awaiting(long expectedMinor, String currency) {
        return new PaymentState(expectedMinor, currency, 0, 0, false, false);
    }

    public PaymentState apply(PaymentFact fact) {
        return new PaymentState(
                expectedMinor,
                currency,
                Math.max(paidMinor, fact.paidMinor()),
                Math.max(refundedMinor, fact.refundedMinor()),
                failed || fact.failed(),
                currencyMismatch || !currency.equalsIgnoreCase(fact.currency()));
    }

    public OrderStatus status() {
        if (currencyMismatch || (paidMinor > 0 && paidMinor != expectedMinor) || refundedMinor > paidMinor) {
            return OrderStatus.NEEDS_REVIEW;
        }
        if (refundedMinor > 0) {
            return refundedMinor == paidMinor ? OrderStatus.REFUNDED : OrderStatus.PARTIALLY_REFUNDED;
        }
        if (paidMinor > 0) {
            return OrderStatus.PAID;
        }
        return failed ? OrderStatus.PAYMENT_FAILED : OrderStatus.PENDING;
    }
}
