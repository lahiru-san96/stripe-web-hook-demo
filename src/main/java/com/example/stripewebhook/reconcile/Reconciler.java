package com.example.stripewebhook.reconcile;

import com.example.stripewebhook.domain.PaymentState;
import com.example.stripewebhook.order.Order;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Compares Stripe's list of payments with our orders. It reports differences and fixes nothing. */
public class Reconciler {

    public List<Mismatch> compare(List<StripePayment> stripePayments, List<Order> orders) {
        List<Mismatch> mismatches = new ArrayList<>();

        Map<String, StripePayment> remaining = new LinkedHashMap<>();
        for (StripePayment payment : stripePayments) {
            if (remaining.putIfAbsent(payment.paymentIntentId(), payment) != null) {
                mismatches.add(new Mismatch(Mismatch.Type.REPEATED_IN_STRIPE_LIST,
                        payment.paymentIntentId(), null, "Listed more than once"));
            }
        }

        for (Order order : orders) {
            StripePayment stripe = remaining.remove(order.paymentIntentId());
            PaymentState ours = order.payment();
            if (stripe == null) {
                if (ours.paidMinor() > 0) {
                    mismatches.add(mismatch(Mismatch.Type.NOT_IN_STRIPE, order,
                            "We show " + ours.paidMinor() + " paid"));
                }
                continue;
            }
            compareOne(stripe, order, mismatches);
        }

        for (StripePayment payment : remaining.values()) {
            if (payment.paidMinor() > 0) {
                mismatches.add(new Mismatch(Mismatch.Type.NO_ORDER, payment.paymentIntentId(), null,
                        "Stripe shows " + payment.paidMinor() + " " + payment.currency() + " paid"));
            }
        }
        return mismatches;
    }

    private static void compareOne(StripePayment stripe, Order order, List<Mismatch> mismatches) {
        PaymentState ours = order.payment();
        if (!ours.currency().equalsIgnoreCase(stripe.currency())) {
            // Amounts in different currencies cannot be compared, so stop here.
            mismatches.add(mismatch(Mismatch.Type.CURRENCY_DIFFERS, order,
                    "Stripe " + stripe.currency() + ", ours " + ours.currency()));
            return;
        }
        if (stripe.paidMinor() > 0 && ours.paidMinor() == 0) {
            mismatches.add(mismatch(Mismatch.Type.PAYMENT_NOT_RECORDED, order,
                    "Stripe shows " + stripe.paidMinor() + " paid, ours is " + ours.status()));
            return;
        }
        if (stripe.paidMinor() != ours.paidMinor()) {
            mismatches.add(mismatch(Mismatch.Type.PAID_AMOUNT_DIFFERS, order,
                    "Stripe " + stripe.paidMinor() + ", ours " + ours.paidMinor()));
        }
        if (stripe.refundedMinor() != ours.refundedMinor()) {
            mismatches.add(mismatch(Mismatch.Type.REFUND_DIFFERS, order,
                    "Stripe " + stripe.refundedMinor() + ", ours " + ours.refundedMinor()));
        }
    }

    private static Mismatch mismatch(Mismatch.Type type, Order order, String detail) {
        return new Mismatch(type, order.paymentIntentId(), order.reference(), detail);
    }
}
