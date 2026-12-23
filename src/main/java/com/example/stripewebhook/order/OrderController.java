package com.example.stripewebhook.order;

import com.example.stripewebhook.domain.PaymentState;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A stand-in for a real checkout. It has no login, so keep the demo on your own machine. */
@RestController
@RequestMapping("/orders")
class OrderController {

    record CreateOrder(String reference, String paymentIntentId, long amountMinor, String currency) {
    }

    record OrderView(String reference, String paymentIntentId, String status,
                     long expectedMinor, long paidMinor, long refundedMinor, String currency) {
        static OrderView of(Order order) {
            PaymentState payment = order.payment();
            return new OrderView(order.reference(), order.paymentIntentId(), payment.status().name(),
                    payment.expectedMinor(), payment.paidMinor(), payment.refundedMinor(), payment.currency());
        }
    }

    private final OrderStore orders;

    OrderController(OrderStore orders) {
        this.orders = orders;
    }

    @PostMapping
    ResponseEntity<OrderView> create(@RequestBody CreateOrder request) {
        if (isBlank(request.reference()) || isBlank(request.paymentIntentId())
                || request.amountMinor() <= 0
                || request.currency() == null || !request.currency().matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException(
                    "reference, paymentIntentId, a positive amountMinor and a 3-letter currency are required");
        }
        Order order = new Order(request.reference(), request.paymentIntentId(),
                PaymentState.awaiting(request.amountMinor(), request.currency().toLowerCase(Locale.ROOT)));
        orders.create(order);
        return ResponseEntity.status(HttpStatus.CREATED).body(OrderView.of(order));
    }

    @GetMapping("/{reference}")
    ResponseEntity<OrderView> get(@PathVariable("reference") String reference) {
        return orders.findByReference(reference)
                .map(order -> ResponseEntity.ok(OrderView.of(order)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
