-- Keep the legacy payload_hash column for existing data, but stop requiring
-- new writes to populate two columns. payload_checksum is the application
-- column used by WebhookEvent and EventIngestionService.

SET @payload_hash_exists = (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'webhook_events'
      AND COLUMN_NAME = 'payload_hash'
);

-- Preserve legacy hashes in the new canonical column when it is empty.
SET @sql = IF(
    @payload_hash_exists = 1,
    'UPDATE webhook_events SET payload_checksum = COALESCE(payload_checksum, payload_hash) WHERE payload_hash IS NOT NULL',
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Reuse the existing MySQL type instead of assuming whether the legacy hash
-- was declared as VARCHAR, CHAR, or another compatible string type.
SET @payload_hash_type = (
    SELECT COLUMN_TYPE
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'webhook_events'
      AND COLUMN_NAME = 'payload_hash'
    LIMIT 1
);

SET @sql = IF(
    @payload_hash_exists = 1,
    CONCAT('ALTER TABLE webhook_events MODIFY COLUMN payload_hash ', @payload_hash_type, ' NULL'),
    'SELECT 1'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
