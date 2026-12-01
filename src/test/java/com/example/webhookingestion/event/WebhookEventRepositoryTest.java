package com.example.webhookingestion.event;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = {
        "DB_PASSWORD=test",
        "spring.datasource.url=jdbc:h2:mem:webhook_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:schema-h2.sql"
})
class WebhookEventRepositoryTest {

    @Autowired
    private WebhookEventRepository repository;

    @Test
    void findsEventBySourceAndIdempotencyKey() {
        WebhookEvent event = repository.save(new WebhookEvent("stripe", "evt_123"));

        Optional<WebhookEvent> result = repository.findBySourceAndIdempotencyKey("stripe", "evt_123");

        assertThat(result).contains(event);
    }

    @Test
    void findsReceivedEventsInCreationOrder() {
        WebhookEvent first = new WebhookEvent("stripe", "evt_1");
        first.setStatus(EventStatus.RECEIVED);
        WebhookEvent second = new WebhookEvent("stripe", "evt_2");
        second.setStatus(EventStatus.RECEIVED);

        repository.save(first);
        repository.save(second);

        assertThat(repository.findTop100ByStatusOrderByCreatedAtAsc(EventStatus.RECEIVED))
                .extracting(WebhookEvent::getIdempotencyKey)
                .containsExactly("evt_1", "evt_2");
    }

    @Test
    void scopesIdempotencyToTheEventSource() {
        repository.saveAndFlush(new WebhookEvent("stripe", "evt_shared"));

        repository.saveAndFlush(new WebhookEvent("github", "evt_shared"));

        assertThatThrownBy(() -> repository.saveAndFlush(new WebhookEvent("stripe", "evt_shared")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void atomicallyClaimsReceivedEventForOneWorker() {
        WebhookEvent event = new WebhookEvent("stripe", "evt_claim");
        event.setStatus(EventStatus.RECEIVED);
        repository.saveAndFlush(event);
        Instant now = Instant.now();

        int claimed = repository.claimReceived(
                event.getId(),
                EventStatus.RECEIVED,
                EventStatus.PROCESSING,
                "worker-1",
                now.plusSeconds(30),
                now
        );

        assertThat(claimed).isEqualTo(1);
        WebhookEvent stored = repository.findById(event.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(EventStatus.PROCESSING);
        assertThat(stored.getLeaseOwner()).isEqualTo("worker-1");
        assertThat(stored.getAttemptCount()).isEqualTo(1);

        assertThat(repository.claimReceived(
                event.getId(),
                EventStatus.RECEIVED,
                EventStatus.PROCESSING,
                "worker-2",
                now.plusSeconds(30),
                now
        )).isZero();
    }

    @Test
    void findsOnlyRetryEventsWithStoredPayloads() {
        WebhookEvent uploadRetry = new WebhookEvent("stripe", "evt_upload_retry");
        uploadRetry.setStatus(EventStatus.RETRY_PENDING);
        uploadRetry.setNextRetryAt(Instant.now().minusSeconds(1));
        repository.save(uploadRetry);

        WebhookEvent processingRetry = new WebhookEvent("stripe", "evt_processing_retry");
        processingRetry.setStatus(EventStatus.RETRY_PENDING);
        processingRetry.setPayloadObjectKey("webhooks/stripe/2/checksum");
        processingRetry.setNextRetryAt(Instant.now().minusSeconds(1));
        repository.save(processingRetry);

        assertThat(repository
                .findTop100ByStatusAndPayloadObjectKeyIsNotNullAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                        EventStatus.RETRY_PENDING, Instant.now()))
                .extracting(WebhookEvent::getIdempotencyKey)
                .containsExactly("evt_processing_retry");
    }
}
