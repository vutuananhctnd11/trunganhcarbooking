-- MySQL. Select the existing database and run after migration 002.
CREATE TABLE IF NOT EXISTS messenger_reward_wallets (
    messenger_psid VARCHAR(64) NOT NULL,
    balance BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (messenger_psid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- NULL marks reviews from before the rewards program. Do not grant them retroactively.
SET @reward_review_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'trip_reviews' AND COLUMN_NAME = 'reward_amount'
), 'SELECT ''Review reward column already exists'' AS migration_status',
   'ALTER TABLE trip_reviews ADD COLUMN reward_amount BIGINT NULL');

PREPARE add_review_reward FROM @reward_review_ddl;
EXECUTE add_review_reward;
DEALLOCATE PREPARE add_review_reward;

-- Existing promotion vouchers keep both loyalty columns NULL.
SET @reward_discount_changes = CONCAT_WS(', ',
    IF(EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'discounts' AND COLUMN_NAME = 'loyalty_owner_psid'
    ), NULL, 'ADD COLUMN loyalty_owner_psid VARCHAR(64) NULL'),
    IF(EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'discounts' AND COLUMN_NAME = 'loyalty_message_key'
    ), NULL, 'ADD COLUMN loyalty_message_key VARCHAR(64) NULL'),
    IF(EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'discounts' AND INDEX_NAME = 'uk_discount_loyalty_message'
    ), NULL, 'ADD UNIQUE KEY uk_discount_loyalty_message (loyalty_message_key)')
);

SET @reward_discount_ddl = IF(@reward_discount_changes = '',
    'SELECT ''Discount reward columns already exist'' AS migration_status',
    CONCAT('ALTER TABLE discounts ', @reward_discount_changes));

PREPARE add_discount_reward FROM @reward_discount_ddl;
EXECUTE add_discount_reward;
DEALLOCATE PREPARE add_discount_reward;
