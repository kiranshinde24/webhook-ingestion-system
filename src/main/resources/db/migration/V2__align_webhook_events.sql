-- This migration is intended for the existing webhook_events table.
-- It does not delete or rewrite existing rows. The unique-index creation is
-- deliberately performed before removal of the old single-column index.

-- MySQL 8.0 does not support ADD COLUMN IF NOT EXISTS. Each guarded
-- statement is deliberately separate so a failed/repaired migration can
-- resume safely after partially applied DDL.
SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'source') = 0,
    'ALTER TABLE webhook_events ADD COLUMN source VARCHAR(100) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'tenant_id') = 0,
    'ALTER TABLE webhook_events ADD COLUMN tenant_id VARCHAR(100) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'provider_event_id') = 0,
    'ALTER TABLE webhook_events ADD COLUMN provider_event_id VARCHAR(255) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'idempotency_key') = 0,
    'ALTER TABLE webhook_events ADD COLUMN idempotency_key VARCHAR(255) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'payload_object_key') = 0,
    'ALTER TABLE webhook_events ADD COLUMN payload_object_key VARCHAR(1024) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'payload_size_bytes') = 0,
    'ALTER TABLE webhook_events ADD COLUMN payload_size_bytes BIGINT NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'payload_checksum') = 0,
    'ALTER TABLE webhook_events ADD COLUMN payload_checksum VARCHAR(128) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'content_type') = 0,
    'ALTER TABLE webhook_events ADD COLUMN content_type VARCHAR(255) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'status') = 0,
    'ALTER TABLE webhook_events ADD COLUMN status VARCHAR(32) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'attempt_count') = 0,
    'ALTER TABLE webhook_events ADD COLUMN attempt_count INT NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'next_retry_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN next_retry_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'lease_owner') = 0,
    'ALTER TABLE webhook_events ADD COLUMN lease_owner VARCHAR(255) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'lease_expires_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN lease_expires_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'last_error') = 0,
    'ALTER TABLE webhook_events ADD COLUMN last_error TEXT NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'created_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN created_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'updated_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN updated_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'received_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN received_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'webhook_events' AND COLUMN_NAME = 'processed_at') = 0,
    'ALTER TABLE webhook_events ADD COLUMN processed_at DATETIME(6) NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Legacy rows have no processing lifecycle. PENDING_UPLOAD is conservative:
-- it prevents workers from treating an unverified legacy payload as received.
UPDATE webhook_events
SET source = COALESCE(source, 'legacy'),
    idempotency_key = COALESCE(idempotency_key, CONCAT('legacy-', id)),
    status = COALESCE(status, 'PENDING_UPLOAD'),
    attempt_count = COALESCE(attempt_count, 0),
    created_at = COALESCE(created_at, CURRENT_TIMESTAMP(6)),
    updated_at = COALESCE(updated_at, CURRENT_TIMESTAMP(6));

-- These constraints intentionally fail the migration if any existing row
-- cannot satisfy the entity contract. No data is removed in that case.
ALTER TABLE webhook_events
    MODIFY COLUMN source VARCHAR(100) NOT NULL,
    MODIFY COLUMN idempotency_key VARCHAR(255) NOT NULL,
    MODIFY COLUMN status VARCHAR(32) NOT NULL,
    MODIFY COLUMN attempt_count INT NOT NULL DEFAULT 0,
    MODIFY COLUMN created_at DATETIME(6) NOT NULL,
    MODIFY COLUMN updated_at DATETIME(6) NOT NULL;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'webhook_events'
       AND INDEX_NAME = 'uk_webhook_events_source_idempotency') = 0,
    'ALTER TABLE webhook_events ADD UNIQUE KEY uk_webhook_events_source_idempotency (source, idempotency_key)',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Find and remove only a unique, single-column idempotency_key index.
-- The composite index above remains in place if this operation fails.
SET @old_idempotency_index = (
    SELECT INDEX_NAME
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'webhook_events'
      AND NON_UNIQUE = 0
      AND INDEX_NAME <> 'PRIMARY'
    GROUP BY INDEX_NAME
    HAVING COUNT(*) = 1
       AND MAX(COLUMN_NAME = 'idempotency_key') = 1
    LIMIT 1
);

SET @drop_old_idempotency_index = IF(
    @old_idempotency_index IS NULL,
    'SELECT 1',
    CONCAT(
        'ALTER TABLE webhook_events DROP INDEX `',
        REPLACE(@old_idempotency_index, '`', '``'),
        '`'
    )
);

PREPARE drop_old_index_statement FROM @drop_old_idempotency_index;
EXECUTE drop_old_index_statement;
DEALLOCATE PREPARE drop_old_index_statement;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'webhook_events'
       AND INDEX_NAME = 'idx_webhook_events_status_created') = 0,
    'CREATE INDEX idx_webhook_events_status_created ON webhook_events (status, created_at)',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'webhook_events'
       AND INDEX_NAME = 'idx_webhook_events_status_retry') = 0,
    'CREATE INDEX idx_webhook_events_status_retry ON webhook_events (status, next_retry_at)',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'webhook_events'
       AND INDEX_NAME = 'idx_webhook_events_status_lease') = 0,
    'CREATE INDEX idx_webhook_events_status_lease ON webhook_events (status, lease_expires_at)',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
