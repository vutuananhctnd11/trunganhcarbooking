-- Select the existing production database before running this migration.
-- Run after all backend instances have stopped using Web Push.
-- Dropping the legacy columns permanently deletes their stored subscriptions.
CREATE TABLE IF NOT EXISTS customer_messenger_profiles (
    phone_number VARCHAR(20) NOT NULL,
    messenger_psid VARCHAR(64) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (phone_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- INFORMATION_SCHEMA checks work on both MySQL and MariaDB and allow reruns
-- when Hibernate has already added either column.
SET @messenger_trip_columns = CONCAT_WS(', ',
    IF(EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'trips'
          AND COLUMN_NAME = 'messenger_psid'
    ), NULL, 'ADD COLUMN messenger_psid VARCHAR(64) NULL'),
    IF(EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'trips'
          AND COLUMN_NAME = 'messenger_link_nonce'
    ), NULL, 'ADD COLUMN messenger_link_nonce VARCHAR(32) NULL')
);

SELECT GROUP_CONCAT(CONCAT('DROP COLUMN `', COLUMN_NAME, '`') ORDER BY COLUMN_NAME SEPARATOR ', ')
INTO @web_push_columns
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'trips'
  AND COLUMN_NAME IN ('push_notificationtrip', 'push_subscription');

SET @trip_changes = CONCAT_WS(', ', NULLIF(@messenger_trip_columns, ''), @web_push_columns);

SET @messenger_trip_ddl = IF(
    @trip_changes = '',
    'SELECT ''Trip notification columns are already migrated'' AS migration_status',
    CONCAT('ALTER TABLE trips ', @trip_changes)
);

PREPARE messenger_trip_migration FROM @messenger_trip_ddl;
EXECUTE messenger_trip_migration;
DEALLOCATE PREPARE messenger_trip_migration;
