package com.example.webhookingestion.event;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookProcessingWorkerTest {

    @Mock
    private WebhookEventRepository repository;

    @Mock
    private WebhookEventProcessor processor;

    @Test
    void processesClaimedReceivedEvent() {
        WebhookEvent event = eventWithId(1L, EventStatus.RECEIVED, 0);
        stubPollCandidates(event, EventStatus.RECEIVED);
        when(repository.claimReceived(any(), any(), any(), anyString(), any(), any())).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(event));

        worker().poll();

        verify(processor).process(event);
        verify(repository).completeProcessing(
                eq(1L),
                eq(EventStatus.PROCESSING),
                eq(EventStatus.PROCESSED),
                eq("worker-1"),
                any());
    }

    @Test
    void doesNotProcessWhenAnotherWorkerWinsTheClaim() {
        WebhookEvent event = eventWithId(1L, EventStatus.RECEIVED, 0);
        stubPollCandidates(event, EventStatus.RECEIVED);
        when(repository.claimReceived(any(), any(), any(), anyString(), any(), any())).thenReturn(0);

        worker().poll();

        verify(processor, never()).process(any());
        verify(repository, never()).findById(any());
    }

    @Test
    void doesNotProcessRetryEventWithoutStoredPayload() {
        WebhookEvent event = org.mockito.Mockito.mock(WebhookEvent.class);
        when(event.getPayloadObjectKey()).thenReturn(null);
        when(repository.findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(
                eq(EventStatus.PROCESSING), any())).thenReturn(List.of());
        when(repository.findTop100ByStatusOrderByCreatedAtAsc(EventStatus.RECEIVED)).thenReturn(List.of());
        when(repository.findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                eq(EventStatus.RETRY_PENDING), any())).thenReturn(List.of(event));

        worker().poll();

        verify(repository, never()).claimRetry(any(), any(), any(), anyString(), any(), any());
        verify(processor, never()).process(any());
    }

    @Test
    void schedulesRetryWhenProcessingFailsBeforeMaximumAttempts() {
        WebhookEvent event = eventWithId(1L, EventStatus.RECEIVED, 1);
        stubPollCandidates(event, EventStatus.RECEIVED);
        when(repository.claimReceived(any(), any(), any(), anyString(), any(), any())).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(event));
        org.mockito.Mockito.doThrow(new IllegalStateException("processing failed"))
                .when(processor).process(event);

        worker().poll();

        verify(repository).recordProcessingFailure(
                eq(1L),
                eq(EventStatus.PROCESSING),
                eq(EventStatus.RETRY_PENDING),
                eq("worker-1"),
                any(),
                eq("processing failed"),
                any());
    }

    @Test
    void marksEventFailedAfterMaximumAttempts() {
        WebhookEvent event = eventWithId(1L, EventStatus.RECEIVED, 3);
        stubPollCandidates(event, EventStatus.RECEIVED);
        when(repository.claimReceived(any(), any(), any(), anyString(), any(), any())).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(event));
        org.mockito.Mockito.doThrow(new IllegalStateException("processing failed"))
                .when(processor).process(event);

        worker().poll();

        verify(repository).recordProcessingFailure(
                eq(1L),
                eq(EventStatus.PROCESSING),
                eq(EventStatus.FAILED),
                eq("worker-1"),
                eq(null),
                eq("processing failed"),
                any());
    }

    @Test
    void releasesExpiredLeaseForRetry() {
        WebhookEvent event = eventWithId(1L, EventStatus.PROCESSING, 1);
        when(repository.findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(
                eq(EventStatus.PROCESSING), any())).thenReturn(List.of(event));
        when(repository.findTop100ByStatusOrderByCreatedAtAsc(EventStatus.RECEIVED)).thenReturn(List.of());
        when(repository.findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                eq(EventStatus.RETRY_PENDING), any())).thenReturn(List.of());

        worker().poll();

        verify(repository).releaseExpiredLease(
                eq(1L),
                eq(EventStatus.PROCESSING),
                eq(EventStatus.RETRY_PENDING),
                any(),
                any());
    }

    @Test
    void retriesFailedEventUntilItBecomesFailed() {
        WebhookEvent event = org.mockito.Mockito.mock(WebhookEvent.class);
        when(event.getId()).thenReturn(1L);
        when(event.getPayloadObjectKey()).thenReturn("webhooks/stripe/1/checksum");
        when(event.getAttemptCount()).thenReturn(1, 2, 3);

        when(repository.findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(
                eq(EventStatus.PROCESSING), any())).thenReturn(List.of());
        when(repository.findTop100ByStatusOrderByCreatedAtAsc(EventStatus.RECEIVED))
                .thenReturn(List.of(event), List.of(), List.of());
        when(repository.findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                eq(EventStatus.RETRY_PENDING), any()))
                .thenReturn(List.of(), List.of(event), List.of(event));
        when(repository.claimReceived(any(), any(), any(), anyString(), any(), any())).thenReturn(1);
        when(repository.claimRetry(any(), any(), any(), anyString(), any(), any())).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(event), Optional.of(event), Optional.of(event));
        org.mockito.Mockito.doThrow(new IllegalStateException("simulated processing failure"))
                .when(processor).process(event);

        WebhookProcessingWorker worker = worker();
        worker.poll();
        worker.poll();
        worker.poll();

        ArgumentCaptor<EventStatus> resultStatus = ArgumentCaptor.forClass(EventStatus.class);
        verify(repository, org.mockito.Mockito.times(3)).recordProcessingFailure(
                eq(1L), eq(EventStatus.PROCESSING), resultStatus.capture(), eq("worker-1"),
                any(), eq("simulated processing failure"), any());
        Assertions.assertThat(resultStatus.getAllValues())
                .containsExactly(EventStatus.RETRY_PENDING, EventStatus.RETRY_PENDING, EventStatus.FAILED);
        verify(processor, org.mockito.Mockito.times(3)).process(event);
    }

    private WebhookProcessingWorker worker() {
        return new WebhookProcessingWorker(repository, processor, "worker-1", 3, 30_000, 1_000);
    }

    private void stubPollCandidates(WebhookEvent event, EventStatus status) {
        when(repository.findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(
                eq(EventStatus.PROCESSING), any())).thenReturn(List.of());
        when(repository.findTop100ByStatusOrderByCreatedAtAsc(status)).thenReturn(List.of(event));
        when(repository.findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                eq(EventStatus.RETRY_PENDING), any())).thenReturn(List.of());
    }

    private WebhookEvent eventWithId(Long id, EventStatus status, int attempts) {
        WebhookEvent event = org.mockito.Mockito.mock(WebhookEvent.class);
        when(event.getId()).thenReturn(id);
        lenient().when(event.getPayloadObjectKey()).thenReturn("webhooks/test/" + id + "/checksum");
        lenient().when(event.getAttemptCount()).thenReturn(attempts);
        return event;
    }
}
