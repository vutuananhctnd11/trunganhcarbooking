--liquibase formatted sql

--changeset trunganhcar:004-create-accounts dbms:mysql,mariadb
--validCheckSum: 9:2f342fbdd1172b5e6c478d2727cf4ff0
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'accounts'
CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255),
    role ENUM('ROLE_ADMIN', 'ROLE_DRIVER') NOT NULL,
    display_name VARCHAR(100),
    enabled BIT NOT NULL,
    driver_id BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_account_username UNIQUE (username),
    CONSTRAINT uk_account_driver UNIQUE (driver_id),
    CONSTRAINT fk_account_driver FOREIGN KEY (driver_id) REFERENCES drivers (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:004-check-legacy-credentials dbms:mysql,mariadb
--preconditions onFail:HALT onError:HALT onFailMessage:drivers must contain both legacy credential columns or neither
--precondition-sql-check expectedResult:0 SELECT MOD(COUNT(*), 2) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME IN ('password', 'role')
SELECT 1;

--changeset trunganhcar:004-copy-accounts dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:1 SELECT IF(COUNT(*) = 2 AND NOT EXISTS (SELECT 1 FROM accounts), 1, 0) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME IN ('password', 'role')
INSERT INTO accounts (username, password_hash, role, display_name, enabled, driver_id)
SELECT
    phone,
    password,
    COALESCE(role, 'ROLE_DRIVER'),
    CASE WHEN role = 'ROLE_ADMIN' THEN full_name END,
    CASE WHEN role = 'ROLE_ADMIN' THEN is_active ELSE TRUE END,
    CASE WHEN role = 'ROLE_ADMIN' THEN NULL ELSE id END
FROM drivers;

--changeset trunganhcar:004-reconcile-legacy-accounts dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:2 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME IN ('password', 'role')
-- Preserve credentials already in use and fill missing hashes for matching accounts.
UPDATE accounts account
JOIN drivers driver ON account.role = COALESCE(driver.role, 'ROLE_DRIVER')
    AND (
        (account.role = 'ROLE_DRIVER' AND account.driver_id = driver.id)
        OR (account.role = 'ROLE_ADMIN' AND account.driver_id IS NULL AND account.username = driver.phone)
    )
SET account.password_hash = driver.password
WHERE account.password_hash IS NULL AND driver.password IS NOT NULL;

-- An occupied username or driver ID with a different role/link fails the changeset.
INSERT INTO accounts (username, password_hash, role, display_name, enabled, driver_id)
SELECT
    driver.phone,
    driver.password,
    COALESCE(driver.role, 'ROLE_DRIVER'),
    CASE WHEN driver.role = 'ROLE_ADMIN' THEN driver.full_name END,
    CASE WHEN driver.role = 'ROLE_ADMIN' THEN driver.is_active ELSE TRUE END,
    CASE WHEN driver.role = 'ROLE_ADMIN' THEN NULL ELSE driver.id END
FROM drivers driver
WHERE NOT EXISTS (
    SELECT 1
    FROM accounts account
    WHERE account.role = COALESCE(driver.role, 'ROLE_DRIVER')
      AND (
          (account.role = 'ROLE_DRIVER' AND account.driver_id = driver.id)
          OR (account.role = 'ROLE_ADMIN' AND account.driver_id IS NULL AND account.username = driver.phone)
      )
);
