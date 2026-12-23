package com.example.stripewebhook.webhook;

import com.example.stripewebhook.order.OrderStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookService {

    private final EventLog events;
    private final OrderStore orders;

    public WebhookService(EventLog events, OrderStore orders) {
        this.events = events;
        this.orders = orders;
    }

    /**
     * Claiming the event and changing the order happen in one transaction. If anything fails,
     * both are undone, Stripe gets an error response, and its retry starts clean.
     */
    @Transactional
    public WebhookOutcome handle(StripeEvent event) {
        if (!events.claim(event)) {
            return WebhookOutcome.DUPLICATE;
        }
        WebhookOutcome outcome = apply(event);
        events.recordOutcome(event.id(), outcome);
        return outcome;
    }

    private WebhookOutcome apply(StripeEvent event) {
        if (event.fact() == null) {
            return WebhookOutcome.IGNORED;
        }
        if (event.paymentIntentId() == null) {
            return WebhookOutcome.UNMATCHED;
        }
        return orders.findForUpdate(event.paymentIntentId())
                .map(order -> {
                    orders.savePayment(order.withPayment(order.payment().apply(event.fact())));
                    return WebhookOutcome.PROCESSED;
                })
                .orElse(WebhookOutcome.UNMATCHED);
    }
}
