package com.example.webhookingestion.event;

public enum EventStatus {
    PENDING_UPLOAD,
    RECEIVED,
    PROCESSING,
    PROCESSED,
    RETRY_PENDING,
    FAILED
}
