package com.example.stripewebhook.webhook;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class StripeSignatureVerifierTest {

    private static final long SENT_AT = 1_800_000_000L;
    private static final byte[] BODY = "{\"id\":\"evt_1\"}".getBytes(StandardCharsets.UTF_8);
    // Worked out separately with: printf '1800000000.{"id":"evt_1"}' | openssl dgst -sha256 -hmac whsec_test
    private static final String SIGNATURE = "45705be2a45ab5acdd1395cc695e9e7073125385ec24194921c401dff44176f8";
    private static final String HEADER = "t=" + SENT_AT + ",v1=" + SIGNATURE;

    @Test
    void acceptsAGenuineSignature() {
        assertDoesNotThrow(() -> verifierAt(SENT_AT + 10).verify(BODY, HEADER));
    }

    @Test
    void acceptsEitherSignatureDuringSecretRotation() {
        String header = "t=" + SENT_AT + ",v1=" + "0".repeat(64) + ",v1=" + SIGNATURE;
        assertDoesNotThrow(() -> verifierAt(SENT_AT).verify(BODY, header));
    }

    @Test
    void rejectsAChangedBody() {
        byte[] changed = "{\"id\":\"evt_2\"}".getBytes(StandardCharsets.UTF_8);
        assertRejected(SENT_AT, changed, HEADER);
    }

    @Test
    void rejectsAnOldRequest() {
        assertDoesNotThrow(() -> verifierAt(SENT_AT + 300).verify(BODY, HEADER));
        assertRejected(SENT_AT + 301, BODY, HEADER);
    }

    @Test
    void rejectsMissingOrMalformedHeaders() {
        assertRejected(SENT_AT, BODY, null);
        assertRejected(SENT_AT, BODY, "");
        assertRejected(SENT_AT, BODY, "nonsense");
        assertRejected(SENT_AT, BODY, "t=" + SENT_AT);
        assertRejected(SENT_AT, BODY, "v1=" + SIGNATURE);
        assertRejected(SENT_AT, BODY, "t=" + SENT_AT + ",v1=not-hex");
        assertRejected(SENT_AT, BODY, "t=" + SENT_AT + ",v0=" + SIGNATURE);
    }

    @Test
    void refusesToStartWithoutASecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new StripeSignatureVerifier(" ", Duration.ofMinutes(5), Clock.systemUTC()));
    }

    private static void assertRejected(long now, byte[] body, String header) {
        assertThrows(InvalidSignatureException.class, () -> verifierAt(now).verify(body, header));
    }

    private static StripeSignatureVerifier verifierAt(long epochSecond) {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(epochSecond), ZoneOffset.UTC);
        return new StripeSignatureVerifier("whsec_test", Duration.ofMinutes(5), clock);
    }
}
