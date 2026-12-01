package com.example.webhookingestion.event;

import com.example.webhookingestion.storage.PayloadStorageService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class EventIngestionService {

    private final WebhookEventRepository repository;
    private final PayloadStorageService storageService;

    public EventIngestionService(WebhookEventRepository repository, PayloadStorageService storageService) {
        this.repository = repository;
        this.storageService = storageService;
    }

    public IngestionResult ingest(
            String source,
            String idempotencyKey,
            byte[] payload,
            String contentType,
            String providerEventId
    ) {
        String payloadChecksum = sha256(payload);

        Optional<WebhookEvent> existing = repository.findBySourceAndIdempotencyKey(source, idempotencyKey);
        if (existing.isPresent()) {
            return resolveExisting(existing.get(), payloadChecksum, payload);
        }

        WebhookEvent event = new WebhookEvent(source, idempotencyKey);
        event.setPayloadChecksum(payloadChecksum);
        event.setPayloadSizeBytes((long) payload.length);
        event.setContentType(contentType);
        event.setProviderEventId(providerEventId);

        try {
            repository.saveAndFlush(event);
        } catch (DataIntegrityViolationException duplicateInsert) {
            // Another request won the unique-constraint race. Read its row and
            // apply the same payload comparison as a normal duplicate request.
            WebhookEvent concurrentEvent = repository
                    .findBySourceAndIdempotencyKey(source, idempotencyKey)
                    .orElseThrow(() -> duplicateInsert);
            return resolveExisting(concurrentEvent, payloadChecksum, payload);
        }

        return uploadAndMarkReceived(event, payload);
    }

    private IngestionResult resolveExisting(WebhookEvent existing, String payloadChecksum, byte[] payload) {
        if (!payloadChecksum.equals(existing.getPayloadChecksum())) {
            throw new IdempotencyConflictException();
        }

        if (existing.getStatus() == EventStatus.RECEIVED || existing.getPayloadObjectKey() != null) {
            return new IngestionResult(existing, true);
        }

        return uploadAndMarkReceived(existing, payload);
    }

    private IngestionResult uploadAndMarkReceived(WebhookEvent event, byte[] payload) {
        try {
            String objectKey = storageService.upload(
                    event.getId(),
                    event.getSource(),
                    event.getPayloadChecksum(),
                    payload,
                    event.getContentType()
            );
            event.setPayloadObjectKey(objectKey);
            event.setStatus(EventStatus.RECEIVED);
            event.setReceivedAt(java.time.Instant.now());
            event.setLastError(null);
            repository.saveAndFlush(event);
            return new IngestionResult(event, false);
        } catch (RuntimeException uploadFailure) {
            event.incrementAttemptCount();
            event.setStatus(EventStatus.RETRY_PENDING);
            event.setLastError(uploadFailure.getMessage());
            repository.saveAndFlush(event);
            throw new PayloadUploadException(uploadFailure);
        }
    }

    static String sha256(byte[] payload) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record IngestionResult(WebhookEvent event, boolean duplicate) {
    }
}
