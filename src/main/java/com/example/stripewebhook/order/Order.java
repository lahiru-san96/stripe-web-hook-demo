package com.example.stripewebhook.order;

import com.example.stripewebhook.domain.PaymentState;

public record Order(String reference, String paymentIntentId, PaymentState payment) {

    public Order withPayment(PaymentState newPayment) {
        return new Order(reference, paymentIntentId, newPayment);
    }
}
