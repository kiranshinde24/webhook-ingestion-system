CREATE TABLE IF NOT EXISTS webhook_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source VARCHAR(100) NOT NULL,
    tenant_id VARCHAR(100) NULL,
    provider_event_id VARCHAR(255) NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    payload_object_key VARCHAR(1024) NULL,
    payload_size_bytes BIGINT NULL,
    payload_checksum VARCHAR(128) NULL,
    content_type VARCHAR(255) NULL,
    status VARCHAR(32) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    next_retry_at DATETIME(6) NULL,
    lease_owner VARCHAR(255) NULL,
    lease_expires_at DATETIME(6) NULL,
    last_error TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    received_at DATETIME(6) NULL,
    processed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_webhook_events_source_idempotency UNIQUE (source, idempotency_key)
);

CREATE INDEX idx_webhook_event_status_created
    ON webhook_events (status, created_at);

CREATE INDEX idx_webhook_event_status_retry
    ON webhook_events (status, next_retry_at);

CREATE INDEX idx_webhook_event_status_lease
    ON webhook_events (status, lease_expires_at);
