package com.example.webhookingestion.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookEventTest {

    @Test
    void newEventStartsPendingUpload() {
        WebhookEvent event = new WebhookEvent("stripe", "evt_123");

        assertThat(event.getStatus()).isEqualTo(EventStatus.PENDING_UPLOAD);
        assertThat(event.getSource()).isEqualTo("stripe");
        assertThat(event.getIdempotencyKey()).isEqualTo("evt_123");
        assertThat(event.getAttemptCount()).isZero();
    }

    @Test
    void eventRetainsPayloadAndLeaseMetadata() {
        WebhookEvent event = new WebhookEvent("stripe", "evt_123");
        Instant leaseExpiry = Instant.parse("2026-01-01T00:00:00Z");

        event.setPayloadObjectKey("stripe/2026/01/evt_123");
        event.setPayloadSizeBytes(1024L);
        event.setPayloadChecksum("sha256:abc");
        event.setStatus(EventStatus.PROCESSING);
        event.incrementAttemptCount();
        event.setLeaseOwner("worker-1");
        event.setLeaseExpiresAt(leaseExpiry);

        assertThat(event.getPayloadObjectKey()).isEqualTo("stripe/2026/01/evt_123");
        assertThat(event.getPayloadSizeBytes()).isEqualTo(1024L);
        assertThat(event.getPayloadChecksum()).isEqualTo("sha256:abc");
        assertThat(event.getStatus()).isEqualTo(EventStatus.PROCESSING);
        assertThat(event.getAttemptCount()).isEqualTo(1);
        assertThat(event.getLeaseOwner()).isEqualTo("worker-1");
        assertThat(event.getLeaseExpiresAt()).isEqualTo(leaseExpiry);
    }
}
