package com.example.webhookingestion.event;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("The idempotency key was already used with a different payload");
    }
}
