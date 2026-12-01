package com.example.webhookingestion.event;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class WebhookProcessingWorker {

    private final WebhookEventRepository repository;
    private final WebhookEventProcessor processor;
    private final String workerId;
    private final int maxAttempts;
    private final long leaseDurationMillis;
    private final long retryDelayMillis;

    public WebhookProcessingWorker(
            WebhookEventRepository repository,
            WebhookEventProcessor processor,
            @Value("${worker.id:local-worker}") String workerId,
            @Value("${worker.max-attempts:3}") int maxAttempts,
            @Value("${worker.lease-duration-ms:30000}") long leaseDurationMillis,
            @Value("${worker.retry-delay-ms:1000}") long retryDelayMillis
    ) {
        this.repository = repository;
        this.processor = processor;
        this.workerId = workerId;
        this.maxAttempts = maxAttempts;
        this.leaseDurationMillis = leaseDurationMillis;
        this.retryDelayMillis = retryDelayMillis;
    }

    @Scheduled(fixedDelayString = "${worker.poll-interval-ms:5000}")
    public void poll() {
        recoverExpiredLeases();
        processReceivedEvents();
        processRetryEvents();
    }

    private void recoverExpiredLeases() {
        Instant now = Instant.now();
        List<WebhookEvent> expired = repository
                .findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(EventStatus.PROCESSING, now);

        for (WebhookEvent event : expired) {
            if (event.getAttemptCount() >= maxAttempts) {
                repository.failExpiredLease(
                        event.getId(),
                        EventStatus.PROCESSING,
                        EventStatus.FAILED,
                        "Worker lease expired after maximum attempts",
                        now
                );
            } else {
                repository.releaseExpiredLease(
                        event.getId(),
                        EventStatus.PROCESSING,
                        EventStatus.RETRY_PENDING,
                        now,
                        now
                );
            }
        }
    }

    private void processReceivedEvents() {
        List<WebhookEvent> events = repository.findTop100ByStatusOrderByCreatedAtAsc(EventStatus.RECEIVED);
        for (WebhookEvent event : events) {
            claimAndProcess(event, false);
        }
    }

    private void processRetryEvents() {
        Instant now = Instant.now();
        List<WebhookEvent> events = repository
                .findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                        EventStatus.RETRY_PENDING, now);
        for (WebhookEvent event : events) {
            claimAndProcess(event, true);
        }
    }

    private void claimAndProcess(WebhookEvent candidate, boolean retry) {
        if (candidate.getPayloadObjectKey() == null) {
            return;
        }

        Instant now = Instant.now();
        Instant leaseExpiresAt = now.plusMillis(leaseDurationMillis);
        int claimed = retry
                ? repository.claimRetry(
                        candidate.getId(),
                        EventStatus.RETRY_PENDING,
                        EventStatus.PROCESSING,
                        workerId,
                        leaseExpiresAt,
                        now)
                : repository.claimReceived(
                        candidate.getId(),
                        EventStatus.RECEIVED,
                        EventStatus.PROCESSING,
                        workerId,
                        leaseExpiresAt,
                        now);

        if (claimed != 1) {
            return;
        }

        WebhookEvent event = repository.findById(candidate.getId()).orElse(null);
        if (event == null) {
            return;
        }

        try {
            processor.process(event);
            repository.completeProcessing(
                    event.getId(),
                    EventStatus.PROCESSING,
                    EventStatus.PROCESSED,
                    workerId,
                    Instant.now()
            );
        } catch (RuntimeException processingFailure) {
            handleProcessingFailure(event, processingFailure);
        }
    }

    private void handleProcessingFailure(WebhookEvent event, RuntimeException failure) {
        EventStatus resultStatus;
        Instant nextRetryAt;
        if (event.getAttemptCount() >= maxAttempts) {
            resultStatus = EventStatus.FAILED;
            nextRetryAt = null;
        } else {
            resultStatus = EventStatus.RETRY_PENDING;
            nextRetryAt = Instant.now().plusMillis(retryDelayMillis);
        }

        repository.recordProcessingFailure(
                event.getId(),
                EventStatus.PROCESSING,
                resultStatus,
                workerId,
                nextRetryAt,
                failure.getMessage(),
                Instant.now()
        );
    }
}
