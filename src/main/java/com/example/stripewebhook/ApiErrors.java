package com.example.stripewebhook;

import com.example.stripewebhook.webhook.InvalidEventException;
import com.example.stripewebhook.webhook.InvalidSignatureException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Anything not listed here becomes a 500, which makes Stripe send the event again. */
@RestControllerAdvice
class ApiErrors {

    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(InvalidSignatureException.class)
    ResponseEntity<Map<String, String>> invalidSignature(InvalidSignatureException e) {
        log.warn("Rejected webhook: {}", e.getMessage()); // the caller gets no detail
        return error(HttpStatus.BAD_REQUEST, "Invalid signature");
    }

    @ExceptionHandler({InvalidEventException.class, IllegalArgumentException.class})
    ResponseEntity<Map<String, String>> badRequest(RuntimeException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, String>> alreadyExists(DuplicateKeyException e) {
        return error(HttpStatus.CONFLICT, "That order reference or payment already exists");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
