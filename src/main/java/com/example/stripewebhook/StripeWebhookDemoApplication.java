package com.example.stripewebhook;

import com.example.stripewebhook.reconcile.Reconciler;
import com.example.stripewebhook.webhook.StripeEventParser;
import com.example.stripewebhook.webhook.StripeSignatureVerifier;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class StripeWebhookDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(StripeWebhookDemoApplication.class, args);
    }

    @Bean
    StripeSignatureVerifier stripeSignatureVerifier(@Value("${stripe.webhook-secret}") String secret) {
        return new StripeSignatureVerifier(secret, Duration.ofMinutes(5), Clock.systemUTC());
    }

    @Bean
    StripeEventParser stripeEventParser() {
        return new StripeEventParser();
    }

    @Bean
    Reconciler reconciler() {
        return new Reconciler();
    }
}
