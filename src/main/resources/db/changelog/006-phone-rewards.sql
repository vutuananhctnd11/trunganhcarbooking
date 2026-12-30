--liquibase formatted sql

--changeset trunganhcar:006-phone-wallets dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS phone_reward_wallets (
                                                    phone_number VARCHAR(20) NOT NULL,
    balance BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (phone_number)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:006-phone-vouchers dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'discounts' AND COLUMN_NAME = 'loyalty_owner_phone'
ALTER TABLE discounts ADD COLUMN loyalty_owner_phone VARCHAR(20);

--changeset trunganhcar:006-transfer-unambiguous-balances dbms:mysql,mariadb
-- Old spending was pooled by PSID. Transfer only balances that can be attributed to one phone.
INSERT IGNORE INTO phone_reward_wallets (phone_number, balance)
SELECT source.phone_number, SUM(wallet.balance)
FROM messenger_reward_wallets wallet
         JOIN (
    SELECT rewarded.messenger_psid, MIN(rewarded.phone_number) AS phone_number
    FROM (
             SELECT trip.messenger_psid,
                    REGEXP_REPLACE(REGEXP_REPLACE(TRIM(trip.customer_phone), '[[:space:].-]', ''), '^[+]84', '0') AS phone_number
             FROM trip_reviews review
                      JOIN trips trip ON trip.id = review.trip_id
             WHERE review.reward_amount > 0 AND trip.messenger_psid IS NOT NULL
         ) rewarded
    GROUP BY rewarded.messenger_psid
    HAVING COUNT(DISTINCT rewarded.phone_number) = 1
) source ON source.messenger_psid = wallet.messenger_psid
WHERE wallet.balance > 0
GROUP BY source.phone_number;
