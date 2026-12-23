package com.example.stripewebhook.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentStateTest {

    private static final PaymentState NEW_ORDER = PaymentState.awaiting(5000, "usd");

    @Test
    void newOrderIsPending() {
        assertEquals(OrderStatus.PENDING, NEW_ORDER.status());
    }

    @Test
    void fullPaymentIsPaid() {
        assertEquals(OrderStatus.PAID, NEW_ORDER.apply(PaymentFact.succeeded(5000, "usd")).status());
    }

    @Test
    void customerCanPayAfterAFailedAttempt() {
        PaymentState failed = NEW_ORDER.apply(PaymentFact.failed("usd"));
        assertEquals(OrderStatus.PAYMENT_FAILED, failed.status());
        assertEquals(OrderStatus.PAID, failed.apply(PaymentFact.succeeded(5000, "usd")).status());
    }

    @Test
    void refundTotalsAreNotAddedTogether() {
        PaymentState state = NEW_ORDER
                .apply(PaymentFact.succeeded(5000, "usd"))
                .apply(PaymentFact.refunded(5000, 1000, "usd"))
                .apply(PaymentFact.refunded(5000, 3000, "usd"));
        assertEquals(3000, state.refundedMinor());
        assertEquals(OrderStatus.PARTIALLY_REFUNDED, state.status());
    }

    @Test
    void wrongAmountOrCurrencyNeedsReview() {
        assertEquals(OrderStatus.NEEDS_REVIEW, NEW_ORDER.apply(PaymentFact.succeeded(4999, "usd")).status());
        assertEquals(OrderStatus.NEEDS_REVIEW, NEW_ORDER.apply(PaymentFact.succeeded(5000, "eur")).status());
    }

    @Test
    void everyArrivalOrderAndRepeatGivesTheSameResult() {
        List<PaymentFact> facts = List.of(
                PaymentFact.failed("usd"),
                PaymentFact.succeeded(5000, "usd"),
                PaymentFact.refunded(5000, 2000, "usd"),
                PaymentFact.refunded(5000, 5000, "usd"));
        List<List<PaymentFact>> orders = permutations(facts);
        assertEquals(24, orders.size());
        for (List<PaymentFact> order : orders) {
            PaymentState state = NEW_ORDER;
            for (PaymentFact fact : order) {
                state = state.apply(fact).apply(fact);
            }
            assertEquals(OrderStatus.REFUNDED, state.status(), () -> "Arrival order: " + order);
            assertEquals(5000, state.paidMinor());
            assertEquals(5000, state.refundedMinor());
        }
    }

    private static <T> List<List<T>> permutations(List<T> items) {
        if (items.isEmpty()) {
            return List.of(List.of());
        }
        List<List<T>> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            List<T> rest = new ArrayList<>(items);
            T first = rest.remove(i);
            for (List<T> tail : permutations(rest)) {
                List<T> one = new ArrayList<>();
                one.add(first);
                one.addAll(tail);
                result.add(one);
            }
        }
        return result;
    }
}
