package com.example.stripewebhook.webhook;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final StripeSignatureVerifier verifier;
    private final StripeEventParser parser;
    private final WebhookService service;

    WebhookController(StripeSignatureVerifier verifier, StripeEventParser parser, WebhookService service) {
        this.verifier = verifier;
        this.parser = parser;
        this.service = service;
    }

    /** Takes raw bytes, because the signature covers the body exactly as it was sent. */
    @PostMapping("/webhooks/stripe")
    Map<String, String> receive(
            @RequestBody byte[] rawBody,
            @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        verifier.verify(rawBody, signature);
        StripeEvent event = parser.parse(rawBody);
        WebhookOutcome outcome = service.handle(event);
        log.info("Stripe event {} ({}): {}", event.id(), event.type(), outcome);
        return Map.of("outcome", outcome.name());
    }
}
