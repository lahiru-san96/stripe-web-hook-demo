package com.example.stripewebhook.order;

import com.example.stripewebhook.domain.PaymentState;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderStore implements OrderStore {

    private static final String SELECT = """
            SELECT reference, payment_intent_id, expected_minor, currency,
                   paid_minor, refunded_minor, failed, currency_mismatch
            FROM orders
            """;

    private final JdbcClient jdbc;

    JdbcOrderStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void create(Order order) {
        jdbc.sql("""
                        INSERT INTO orders (reference, payment_intent_id, expected_minor, currency, status)
                        VALUES (:reference, :paymentIntentId, :expected, :currency, :status)
                        """)
                .param("reference", order.reference())
                .param("paymentIntentId", order.paymentIntentId())
                .param("expected", order.payment().expectedMinor())
                .param("currency", order.payment().currency())
                .param("status", order.payment().status().name())
                .update();
    }

    @Override
    public Optional<Order> findByReference(String reference) {
        return jdbc.sql(SELECT + " WHERE reference = :reference")
                .param("reference", reference)
                .query(JdbcOrderStore::map)
                .optional();
    }

    @Override
    public Optional<Order> findForUpdate(String paymentIntentId) {
        return jdbc.sql(SELECT + " WHERE payment_intent_id = :paymentIntentId FOR UPDATE")
                .param("paymentIntentId", paymentIntentId)
                .query(JdbcOrderStore::map)
                .optional();
    }

    @Override
    public void savePayment(Order order) {
        PaymentState payment = order.payment();
        jdbc.sql("""
                        UPDATE orders
                        SET paid_minor = :paid, refunded_minor = :refunded, failed = :failed,
                            currency_mismatch = :currencyMismatch, status = :status, updated_at = now()
                        WHERE payment_intent_id = :paymentIntentId
                        """)
                .param("paid", payment.paidMinor())
                .param("refunded", payment.refundedMinor())
                .param("failed", payment.failed())
                .param("currencyMismatch", payment.currencyMismatch())
                .param("status", payment.status().name())
                .param("paymentIntentId", order.paymentIntentId())
                .update();
    }

    @Override
    public List<Order> findAll() {
        return jdbc.sql(SELECT + " ORDER BY reference").query(JdbcOrderStore::map).list();
    }

    private static Order map(ResultSet rs, int row) throws SQLException {
        return new Order(
                rs.getString("reference"),
                rs.getString("payment_intent_id"),
                new PaymentState(
                        rs.getLong("expected_minor"),
                        rs.getString("currency"),
                        rs.getLong("paid_minor"),
                        rs.getLong("refunded_minor"),
                        rs.getBoolean("failed"),
                        rs.getBoolean("currency_mismatch")));
    }
}
