package com.example.stripewebhook.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Checks the Stripe-Signature header: HMAC-SHA256 over "{timestamp}.{raw body}".
 *
 * <p>Stripe's own Java library does this with {@code Webhook.constructEvent}. It is written out
 * here to show each check.
 */
public class StripeSignatureVerifier {

    private final byte[] secret;
    private final Duration tolerance;
    private final Clock clock;

    public StripeSignatureVerifier(String secret, Duration tolerance, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("The Stripe webhook secret is not set");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.tolerance = tolerance;
        this.clock = clock;
    }

    /** The body must be the exact bytes received: re-formatted JSON has a different signature. */
    public void verify(byte[] rawBody, String header) {
        if (header == null || header.isBlank()) {
            throw new InvalidSignatureException("Missing Stripe-Signature header");
        }
        String timestamp = null;
        List<String> signatures = new ArrayList<>();
        for (String part : header.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length != 2) {
                continue;
            }
            if (pair[0].equals("t")) {
                timestamp = pair[1];
            } else if (pair[0].equals("v1")) {
                signatures.add(pair[1]); // more than one while a secret is being rotated
            }
        }
        if (timestamp == null || signatures.isEmpty()) {
            throw new InvalidSignatureException("Malformed Stripe-Signature header");
        }

        byte[] expected = sign(timestamp, rawBody);
        boolean matches = false;
        for (String signature : signatures) {
            matches |= MessageDigest.isEqual(expected, decodeHex(signature)); // constant time
        }
        if (!matches) {
            throw new InvalidSignatureException("Signature does not match");
        }
        checkAge(timestamp);
    }

    private void checkAge(String timestamp) {
        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new InvalidSignatureException("Malformed timestamp");
        }
        long ageSeconds = Math.abs(clock.instant().getEpochSecond() - sentAt);
        if (ageSeconds > tolerance.toSeconds()) {
            throw new InvalidSignatureException("Timestamp is outside the allowed window");
        }
    }

    private byte[] sign(String timestamp, byte[] rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(rawBody);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    private static byte[] decodeHex(String value) {
        try {
            return HexFormat.of().parseHex(value);
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }
}
