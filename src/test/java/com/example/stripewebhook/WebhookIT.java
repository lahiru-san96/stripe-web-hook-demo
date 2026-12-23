package com.example.stripewebhook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Runs the whole application against a real PostgreSQL. Start it first: docker compose up -d --wait */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "stripe.webhook-secret=" + WebhookIT.SECRET)
class WebhookIT {

    static final String SECRET = "whsec_integration_test";

    @Autowired
    private Environment environment;

    @Autowired
    private JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final String run = UUID.randomUUID().toString().substring(0, 8);
    private final String order = "order-" + run;
    private final String payment = "pi_" + run;

    @Test
    void twentySimultaneousDeliveriesOfOneEventAreProcessedOnce() throws Exception {
        createOrder();
        String body = succeeded("evt_" + run);
        String signature = sign(body);

        List<CompletableFuture<HttpResponse<String>>> calls = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            calls.add(http.sendAsync(webhook(body, signature), HttpResponse.BodyHandlers.ofString()));
        }

        int processed = 0;
        int duplicates = 0;
        for (CompletableFuture<HttpResponse<String>> call : calls) {
            HttpResponse<String> response = call.get();
            assertEquals(200, response.statusCode());
            if (response.body().contains("PROCESSED")) {
                processed++;
            } else if (response.body().contains("DUPLICATE")) {
                duplicates++;
            }
        }
        assertEquals(1, processed);
        assertEquals(19, duplicates);
        assertEquals("PAID", status());
    }

    @Test
    void aFailureUndoesTheEventSoARetryWorks() throws Exception {
        createOrder();
        String body = succeeded("evt_" + run);
        String constraint = "block_" + run;
        // Make the order update fail after the event has been claimed.
        jdbc.sql("ALTER TABLE orders ADD CONSTRAINT " + constraint
                + " CHECK (reference <> '" + order + "' OR status <> 'PAID')").update();
        try {
            assertEquals(500, send(webhook(body, sign(body))).statusCode());
            assertEquals("PENDING", status());
        } finally {
            jdbc.sql("ALTER TABLE orders DROP CONSTRAINT " + constraint).update();
        }
        assertTrue(send(webhook(body, sign(body))).body().contains("PROCESSED"));
        assertEquals("PAID", status());
    }

    @Test
    void aForgedRequestIsRejected() throws Exception {
        createOrder();
        String body = succeeded("evt_" + run);
        String forged = "t=" + Instant.now().getEpochSecond() + ",v1=" + "0".repeat(64);
        assertEquals(400, send(webhook(body, forged)).statusCode());
        assertEquals("PENDING", status());
    }

    private void createOrder() throws Exception {
        String body = "{\"reference\":\"%s\",\"paymentIntentId\":\"%s\",\"amountMinor\":5000,\"currency\":\"usd\"}"
                .formatted(order, payment);
        HttpRequest request = HttpRequest.newBuilder(uri("/orders"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        assertEquals(201, send(request).statusCode());
    }

    private String succeeded(String eventId) {
        return ("{\"id\":\"%s\",\"type\":\"payment_intent.succeeded\",\"created\":1800000000,"
                + "\"data\":{\"object\":{\"id\":\"%s\",\"amount_received\":5000,\"currency\":\"usd\"}}}")
                .formatted(eventId, payment);
    }

    private HttpRequest webhook(String body, String signature) {
        return HttpRequest.newBuilder(uri("/webhooks/stripe"))
                .header("Content-Type", "application/json")
                .header("Stripe-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + environment.getRequiredProperty("local.server.port") + path);
    }

    private String status() {
        return jdbc.sql("SELECT status FROM orders WHERE reference = :reference")
                .param("reference", order)
                .query(String.class)
                .single();
    }

    private static String sign(String body) throws Exception {
        long now = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] signature = mac.doFinal((now + "." + body).getBytes(StandardCharsets.UTF_8));
        return "t=" + now + ",v1=" + HexFormat.of().formatHex(signature);
    }
}
