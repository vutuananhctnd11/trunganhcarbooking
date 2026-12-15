--liquibase formatted sql

--changeset trunganhcar:004-create-accounts dbms:mysql,mariadb
CREATE TABLE accounts (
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

--changeset trunganhcar:004-copy-accounts dbms:mysql,mariadb
INSERT INTO accounts (username, password_hash, role, display_name, enabled, driver_id)
SELECT
    phone,
    password,
    COALESCE(role, 'ROLE_DRIVER'),
    CASE WHEN role = 'ROLE_ADMIN' THEN full_name END,
    CASE WHEN role = 'ROLE_ADMIN' THEN is_active ELSE TRUE END,
    CASE WHEN role = 'ROLE_ADMIN' THEN NULL ELSE id END
FROM drivers;
