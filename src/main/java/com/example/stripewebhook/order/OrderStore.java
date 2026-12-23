package com.example.stripewebhook.order;

import java.util.List;
import java.util.Optional;

public interface OrderStore {
    void create(Order order);

    Optional<Order> findByReference(String reference);

    /** Locks the order row, so different events for one order are applied one at a time. */
    Optional<Order> findForUpdate(String paymentIntentId);

    void savePayment(Order order);

    List<Order> findAll();
}
