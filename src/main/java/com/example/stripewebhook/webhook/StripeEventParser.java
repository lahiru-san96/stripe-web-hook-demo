package com.example.stripewebhook.webhook;

import com.example.stripewebhook.domain.PaymentFact;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class StripeEventParser {

    private final JsonMapper mapper = JsonMapper.builder().build();

    public StripeEvent parse(byte[] rawBody) {
        JsonNode root;
        try {
            root = mapper.readTree(new String(rawBody, StandardCharsets.UTF_8));
        } catch (JacksonException e) {
            throw new InvalidEventException("Body is not valid JSON");
        }
        String id = text(root, "id");
        String type = text(root, "type");
        Instant created = Instant.ofEpochSecond(amount(root, "created"));
        JsonNode object = root.path("data").path("object");

        return switch (type) {
            case "payment_intent.succeeded" -> new StripeEvent(id, type, created, text(object, "id"),
                    PaymentFact.succeeded(amount(object, "amount_received"), text(object, "currency")));
            case "payment_intent.payment_failed" -> new StripeEvent(id, type, created, text(object, "id"),
                    PaymentFact.failed(text(object, "currency")));
            // The object here is a charge. amount_refunded is the total refunded so far.
            case "charge.refunded" -> new StripeEvent(id, type, created, optionalText(object, "payment_intent"),
                    PaymentFact.refunded(amount(object, "amount_captured"), amount(object, "amount_refunded"),
                            text(object, "currency")));
            default -> new StripeEvent(id, type, created, null, null);
        };
    }

    private static String text(JsonNode node, String field) {
        String value = optionalText(node, field);
        if (value == null || value.isBlank()) {
            throw new InvalidEventException("Missing field: " + field);
        }
        return value;
    }

    private static String optionalText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.asString() : null;
    }

    private static long amount(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isIntegralNumber() || value.longValue() < 0) {
            throw new InvalidEventException("Missing or invalid number: " + field);
        }
        return value.longValue();
    }
}
