--liquibase formatted sql

--changeset trunganhcar:008-auth-sessions dbms:mysql,mariadb
CREATE TABLE auth_sessions (
    id VARCHAR(36) NOT NULL,
    account_id BIGINT NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_auth_session_refresh_token UNIQUE (refresh_token_hash),
    CONSTRAINT fk_auth_session_account FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE,
    INDEX idx_auth_session_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
