package com.example.webhookingestion.event;

import com.example.webhookingestion.storage.PayloadStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventIngestionServiceTest {

    @Mock
    private WebhookEventRepository repository;

    @Mock
    private PayloadStorageService storageService;

    @Test
    void savesNewEventWithPayloadMetadataAndHash() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        byte[] payload = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(WebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(storageService.upload(any(), anyString(), anyString(), any(byte[].class), nullable(String.class)))
                .thenReturn("webhooks/stripe/1/hash");

        EventIngestionService.IngestionResult result = service.ingest(
                "stripe", "evt_1", payload, "application/json", "provider-1");

        assertThat(result.duplicate()).isFalse();
        assertThat(result.event().getPayloadSizeBytes()).isEqualTo((long) payload.length);
        assertThat(result.event().getPayloadChecksum())
                .isEqualTo(EventIngestionService.sha256(payload));
        assertThat(result.event().getStatus()).isEqualTo(EventStatus.RECEIVED);
        assertThat(result.event().getPayloadObjectKey()).isEqualTo("webhooks/stripe/1/hash");
    }

    @Test
    void acceptsDuplicateWhenPayloadHashMatches() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        byte[] payload = "same".getBytes(StandardCharsets.UTF_8);
        WebhookEvent existing = existingEvent("stripe", "evt_1", payload);
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.of(existing));

        EventIngestionService.IngestionResult result = service.ingest(
                "stripe", "evt_1", payload, "application/json", null);

        assertThat(result.duplicate()).isTrue();
        assertThat(result.event()).isSameAs(existing);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsSameKeyWithDifferentPayload() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        WebhookEvent existing = existingEvent("stripe", "evt_1", "original".getBytes(StandardCharsets.UTF_8));
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.ingest(
                "stripe", "evt_1", "changed".getBytes(StandardCharsets.UTF_8), "application/json", null))
                .isInstanceOf(IdempotencyConflictException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void resolvesConcurrentInsertAsDuplicateAfterDatabaseConstraintRace() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        byte[] payload = "same".getBytes(StandardCharsets.UTF_8);
        WebhookEvent existing = existingEvent("stripe", "evt_1", payload);
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.empty(), Optional.of(existing));
        when(repository.saveAndFlush(any(WebhookEvent.class)))
                .thenThrow(new DataIntegrityViolationException("unique constraint"));

        EventIngestionService.IngestionResult result = service.ingest(
                "stripe", "evt_1", payload, "application/json", null);

        assertThat(result.duplicate()).isTrue();
        assertThat(result.event()).isSameAs(existing);
    }

    @Test
    void keepsEventForRetryWhenUploadFails() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        byte[] payload = "retry-me".getBytes(StandardCharsets.UTF_8);
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(WebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(storageService.upload(any(), anyString(), anyString(), any(byte[].class), nullable(String.class)))
                .thenThrow(new RuntimeException("R2 unavailable"));

        assertThatThrownBy(() -> service.ingest(
                "stripe", "evt_1", payload, "application/json", null))
                .isInstanceOf(PayloadUploadException.class);

        ArgumentCaptor<WebhookEvent> events = ArgumentCaptor.forClass(WebhookEvent.class);
        verify(repository, times(2)).saveAndFlush(events.capture());
        WebhookEvent saved = events.getAllValues().get(1);
        assertThat(saved.getStatus()).isEqualTo(EventStatus.RETRY_PENDING);
        assertThat(saved.getAttemptCount()).isEqualTo(1);
        assertThat(saved.getLastError()).isEqualTo("R2 unavailable");
    }

    @Test
    void retriesAnIncompleteExistingEventWithoutCreatingAnotherRow() {
        EventIngestionService service = new EventIngestionService(repository, storageService);
        byte[] payload = "retry-me".getBytes(StandardCharsets.UTF_8);
        WebhookEvent existing = existingEvent("stripe", "evt_1", payload);
        existing.setStatus(EventStatus.RETRY_PENDING);
        existing.setPayloadObjectKey(null);
        when(repository.findBySourceAndIdempotencyKey("stripe", "evt_1"))
                .thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(any(WebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(storageService.upload(any(), anyString(), anyString(), any(byte[].class), nullable(String.class)))
                .thenReturn("webhooks/stripe/1/retry");

        EventIngestionService.IngestionResult result = service.ingest(
                "stripe", "evt_1", payload, "application/json", null);

        assertThat(result.duplicate()).isFalse();
        assertThat(result.event().getStatus()).isEqualTo(EventStatus.RECEIVED);
        assertThat(result.event().getPayloadObjectKey()).isEqualTo("webhooks/stripe/1/retry");
    }

    private WebhookEvent existingEvent(String source, String key, byte[] payload) {
        WebhookEvent event = new WebhookEvent(source, key);
        event.setPayloadChecksum(EventIngestionService.sha256(payload));
        event.setStatus(EventStatus.RECEIVED);
        event.setPayloadObjectKey("webhooks/stripe/1/existing");
        return event;
    }
}
