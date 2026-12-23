package com.example.stripewebhook.webhook;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.stripewebhook.domain.OrderStatus;
import com.example.stripewebhook.domain.PaymentFact;
import com.example.stripewebhook.domain.PaymentState;
import com.example.stripewebhook.order.Order;
import com.example.stripewebhook.order.OrderStore;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WebhookServiceTest {

    private final FakeOrders orders = new FakeOrders();
    private final FakeEvents events = new FakeEvents();
    private final WebhookService service = new WebhookService(events, orders);

    @BeforeEach
    void anOrderForFiftyDollars() {
        orders.create(new Order("order-1", "pi_1", PaymentState.awaiting(5000, "usd")));
    }

    @Test
    void duplicateEventChangesNothing() {
        StripeEvent paid = event("evt_1", "pi_1", PaymentFact.succeeded(5000, "usd"));
        assertEquals(WebhookOutcome.PROCESSED, service.handle(paid));
        assertEquals(WebhookOutcome.DUPLICATE, service.handle(paid));
        assertEquals(1, orders.saves);
        assertEquals(OrderStatus.PAID, status());
    }

    @Test
    void refundArrivingBeforeThePaymentStillEndsRefunded() {
        service.handle(event("evt_2", "pi_1", PaymentFact.refunded(5000, 5000, "usd")));
        service.handle(event("evt_1", "pi_1", PaymentFact.succeeded(5000, "usd")));
        assertEquals(OrderStatus.REFUNDED, status());
    }

    @Test
    void unknownPaymentsAndOtherEventTypesAreRecorded() {
        assertEquals(WebhookOutcome.UNMATCHED,
                service.handle(event("evt_3", "pi_unknown", PaymentFact.succeeded(5000, "usd"))));
        assertEquals(WebhookOutcome.UNMATCHED,
                service.handle(event("evt_4", null, PaymentFact.refunded(5000, 100, "usd"))));
        assertEquals(WebhookOutcome.IGNORED, service.handle(event("evt_5", null, null)));
        assertEquals(3, events.outcomes.size());
        assertEquals(0, orders.saves);
    }

    private OrderStatus status() {
        return orders.findByReference("order-1").orElseThrow().payment().status();
    }

    private static StripeEvent event(String id, String paymentIntentId, PaymentFact fact) {
        return new StripeEvent(id, "test", Instant.ofEpochSecond(1_800_000_000L), paymentIntentId, fact);
    }

    private static class FakeEvents implements EventLog {
        final Set<String> claimed = new HashSet<>();
        final Map<String, WebhookOutcome> outcomes = new HashMap<>();

        @Override
        public boolean claim(StripeEvent event) {
            return claimed.add(event.id());
        }

        @Override
        public void recordOutcome(String eventId, WebhookOutcome outcome) {
            outcomes.put(eventId, outcome);
        }
    }

    private static class FakeOrders implements OrderStore {
        final Map<String, Order> byPayment = new HashMap<>();
        int saves;

        @Override
        public void create(Order order) {
            byPayment.put(order.paymentIntentId(), order);
        }

        @Override
        public Optional<Order> findByReference(String reference) {
            return byPayment.values().stream().filter(o -> o.reference().equals(reference)).findFirst();
        }

        @Override
        public Optional<Order> findForUpdate(String paymentIntentId) {
            return Optional.ofNullable(byPayment.get(paymentIntentId));
        }

        @Override
        public void savePayment(Order order) {
            saves++;
            byPayment.put(order.paymentIntentId(), order);
        }

        @Override
        public List<Order> findAll() {
            return List.copyOf(byPayment.values());
        }
    }
}
