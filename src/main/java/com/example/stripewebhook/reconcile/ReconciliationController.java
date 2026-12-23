package com.example.stripewebhook.reconcile;

import com.example.stripewebhook.order.OrderStore;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReconciliationController {

    record Report(int stripePayments, int mismatchCount, List<Mismatch> mismatches) {
    }

    private final Reconciler reconciler;
    private final OrderStore orders;

    ReconciliationController(Reconciler reconciler, OrderStore orders) {
        this.reconciler = reconciler;
        this.orders = orders;
    }

    @PostMapping("/reconciliation")
    Report reconcile(@RequestBody List<StripePayment> stripePayments) {
        for (StripePayment payment : stripePayments) {
            if (payment == null || payment.paymentIntentId() == null || payment.currency() == null) {
                throw new IllegalArgumentException("Every payment needs a paymentIntentId and a currency");
            }
        }
        List<Mismatch> mismatches = reconciler.compare(stripePayments, orders.findAll());
        return new Report(stripePayments.size(), mismatches.size(), mismatches);
    }
}
