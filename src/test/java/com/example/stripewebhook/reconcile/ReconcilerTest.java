package com.example.stripewebhook.reconcile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.stripewebhook.domain.PaymentFact;
import com.example.stripewebhook.domain.PaymentState;
import com.example.stripewebhook.order.Order;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReconcilerTest {

    private final Reconciler reconciler = new Reconciler();

    @Test
    void matchingRecordsGiveAnEmptyReport() {
        assertTrue(reconciler.compare(List.of(stripe(1, 5000, 1000)), List.of(paid(1, 5000, 1000))).isEmpty());
    }

    @Test
    void unpaidOrdersAndAbandonedPaymentsAreNotMismatches() {
        assertTrue(reconciler.compare(List.of(stripe(2, 0, 0)), List.of(unpaid(1), unpaid(2))).isEmpty());
        assertTrue(reconciler.compare(List.of(stripe(3, 0, 0)), List.of()).isEmpty());
    }

    /** 10,000 payments with 70 planted errors. Every one must be found, with no false alarms. */
    @Test
    void findsEveryPlantedErrorInTenThousandPayments() {
        List<StripePayment> stripe = new ArrayList<>();
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) {
            StripePayment payment = stripe(i, 5000, 1000);
            Order order = paid(i, 5000, 1000);
            switch (i / 10) { // the first 70 records hold the errors, ten of each kind
                case 0 -> stripe.add(payment);
                case 1 -> orders.add(order);
                case 2 -> {
                    stripe.add(payment);
                    orders.add(unpaid(i));
                }
                case 3 -> {
                    stripe.add(payment);
                    orders.add(paid(i, 4000, 1000));
                }
                case 4 -> {
                    stripe.add(payment);
                    orders.add(paid(i, 5000, 0));
                }
                case 5 -> {
                    stripe.add(new StripePayment(id(i), 5000, 1000, "eur"));
                    orders.add(order);
                }
                case 6 -> {
                    stripe.add(payment);
                    stripe.add(payment);
                    orders.add(order);
                }
                default -> {
                    stripe.add(payment);
                    orders.add(order);
                }
            }
        }

        Map<Mismatch.Type, Integer> found = new EnumMap<>(Mismatch.Type.class);
        for (Mismatch mismatch : reconciler.compare(stripe, orders)) {
            found.merge(mismatch.type(), 1, Integer::sum);
        }

        Map<Mismatch.Type, Integer> planted = new EnumMap<>(Mismatch.Type.class);
        for (Mismatch.Type type : Mismatch.Type.values()) {
            planted.put(type, 10);
        }
        assertEquals(planted, found);
    }

    private static String id(int i) {
        return "pi_" + i;
    }

    private static StripePayment stripe(int i, long paid, long refunded) {
        return new StripePayment(id(i), paid, refunded, "usd");
    }

    private static Order unpaid(int i) {
        return new Order("order-" + i, id(i), PaymentState.awaiting(5000, "usd"));
    }

    private static Order paid(int i, long paid, long refunded) {
        Order order = unpaid(i);
        return order.withPayment(order.payment().apply(PaymentFact.refunded(paid, refunded, "usd")));
    }
}
