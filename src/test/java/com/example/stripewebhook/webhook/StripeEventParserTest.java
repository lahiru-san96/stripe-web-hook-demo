package com.example.stripewebhook.webhook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.stripewebhook.domain.PaymentFact;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class StripeEventParserTest {

    private final StripeEventParser parser = new StripeEventParser();

    @Test
    void readsASuccessfulPayment() {
        StripeEvent event = parse("payment_intent.succeeded",
                "{\"id\":\"pi_1\",\"amount_received\":5000,\"currency\":\"usd\"}");
        assertEquals("evt_1", event.id());
        assertEquals("pi_1", event.paymentIntentId());
        assertEquals(PaymentFact.succeeded(5000, "usd"), event.fact());
    }

    @Test
    void readsAFailedPayment() {
        StripeEvent event = parse("payment_intent.payment_failed", "{\"id\":\"pi_1\",\"currency\":\"usd\"}");
        assertEquals(PaymentFact.failed("usd"), event.fact());
    }

    @Test
    void readsARefundFromItsCharge() {
        StripeEvent event = parse("charge.refunded", "{\"id\":\"ch_1\",\"payment_intent\":\"pi_1\","
                + "\"amount_captured\":5000,\"amount_refunded\":2000,\"currency\":\"usd\"}");
        assertEquals("pi_1", event.paymentIntentId());
        assertEquals(PaymentFact.refunded(5000, 2000, "usd"), event.fact());
    }

    @Test
    void refundWithoutAPaymentIntentIsKeptButUnlinked() {
        StripeEvent event = parse("charge.refunded", "{\"id\":\"ch_1\",\"payment_intent\":null,"
                + "\"amount_captured\":5000,\"amount_refunded\":2000,\"currency\":\"usd\"}");
        assertNull(event.paymentIntentId());
    }

    @Test
    void otherEventTypesHaveNoFact() {
        assertNull(parse("customer.created", "{\"id\":\"cus_1\"}").fact());
    }

    @Test
    void rejectsBadBodies() {
        assertInvalid("not json");
        assertInvalid("");
        assertInvalid("[]");
        assertInvalid("{\"type\":\"payment_intent.succeeded\",\"created\":1}");
        assertInvalid(json("payment_intent.succeeded", "{\"id\":\"pi_1\",\"amount_received\":\"5000\",\"currency\":\"usd\"}"));
        assertInvalid(json("payment_intent.succeeded", "{\"id\":\"pi_1\",\"amount_received\":-1,\"currency\":\"usd\"}"));
    }

    private void assertInvalid(String body) {
        assertThrows(InvalidEventException.class, () -> parser.parse(body.getBytes(StandardCharsets.UTF_8)));
    }

    private StripeEvent parse(String type, String object) {
        return parser.parse(json(type, object).getBytes(StandardCharsets.UTF_8));
    }

    private static String json(String type, String object) {
        return "{\"id\":\"evt_1\",\"type\":\"" + type + "\",\"created\":1800000000,\"data\":{\"object\":" + object + "}}";
    }
}
