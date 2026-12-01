package com.example.webhookingestion.event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {

    Optional<WebhookEvent> findBySourceAndIdempotencyKey(String source, String idempotencyKey);

    List<WebhookEvent> findTop100ByStatusOrderByCreatedAtAsc(EventStatus status);

    List<WebhookEvent> findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            EventStatus status,
            Instant now
    );

    List<WebhookEvent> findTop100ByStatusAndLeaseExpiresAtBeforeOrderByLeaseExpiresAtAsc(
            EventStatus status,
            Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :processingStatus,
                   e.leaseOwner = :leaseOwner,
                   e.leaseExpiresAt = :leaseExpiresAt,
                   e.attemptCount = e.attemptCount + 1,
                   e.updatedAt = :now
             where e.id = :eventId
               and e.status = :expectedStatus
               and (e.leaseExpiresAt is null or e.leaseExpiresAt < :now)
            """)
    int claimReceived(
            @Param("eventId") Long eventId,
            @Param("expectedStatus") EventStatus expectedStatus,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("leaseOwner") String leaseOwner,
            @Param("leaseExpiresAt") Instant leaseExpiresAt,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :processingStatus,
                   e.leaseOwner = :leaseOwner,
                   e.leaseExpiresAt = :leaseExpiresAt,
                   e.attemptCount = e.attemptCount + 1,
                   e.updatedAt = :now
             where e.id = :eventId
               and e.status = :expectedStatus
               and e.nextRetryAt <= :now
               and (e.leaseExpiresAt is null or e.leaseExpiresAt < :now)
            """)
    int claimRetry(
            @Param("eventId") Long eventId,
            @Param("expectedStatus") EventStatus expectedStatus,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("leaseOwner") String leaseOwner,
            @Param("leaseExpiresAt") Instant leaseExpiresAt,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :retryStatus,
                   e.leaseOwner = null,
                   e.leaseExpiresAt = null,
                   e.nextRetryAt = :nextRetryAt,
                   e.updatedAt = :now
             where e.id = :eventId
               and e.status = :processingStatus
               and e.leaseExpiresAt < :now
            """)
    int releaseExpiredLease(
            @Param("eventId") Long eventId,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("retryStatus") EventStatus retryStatus,
            @Param("nextRetryAt") Instant nextRetryAt,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :failedStatus,
                   e.leaseOwner = null,
                   e.leaseExpiresAt = null,
                   e.lastError = :error,
                   e.updatedAt = :now
             where e.id = :eventId
               and e.status = :processingStatus
               and e.leaseExpiresAt < :now
            """)
    int failExpiredLease(
            @Param("eventId") Long eventId,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("failedStatus") EventStatus failedStatus,
            @Param("error") String error,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :processedStatus,
                   e.leaseOwner = null,
                   e.leaseExpiresAt = null,
                   e.nextRetryAt = null,
                   e.lastError = null,
                   e.processedAt = :processedAt,
                   e.updatedAt = :processedAt
             where e.id = :eventId
               and e.status = :processingStatus
               and e.leaseOwner = :workerId
            """)
    int completeProcessing(
            @Param("eventId") Long eventId,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("processedStatus") EventStatus processedStatus,
            @Param("workerId") String workerId,
            @Param("processedAt") Instant processedAt
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update WebhookEvent e
               set e.status = :resultStatus,
                   e.leaseOwner = null,
                   e.leaseExpiresAt = null,
                   e.nextRetryAt = :nextRetryAt,
                   e.lastError = :error,
                   e.updatedAt = :now
             where e.id = :eventId
               and e.status = :processingStatus
               and e.leaseOwner = :workerId
            """)
    int recordProcessingFailure(
            @Param("eventId") Long eventId,
            @Param("processingStatus") EventStatus processingStatus,
            @Param("resultStatus") EventStatus resultStatus,
            @Param("workerId") String workerId,
            @Param("nextRetryAt") Instant nextRetryAt,
            @Param("error") String error,
            @Param("now") Instant now
    );
}
