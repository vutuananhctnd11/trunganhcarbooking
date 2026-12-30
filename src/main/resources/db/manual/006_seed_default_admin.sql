-- Run against the intended database after Liquibase creates accounts.
-- This script leaves an existing username and its password unchanged.
INSERT INTO accounts (username, password_hash, role, display_name, enabled)
SELECT 'admin1107', '$2a$10$xzZKd49NsDH/7Db4uythiuVnIwjqa2Glj8gIxvAbwec3ap8iu4C9i', 'ROLE_ADMIN', 'Admin', TRUE
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE username = 'admin1107');
INSERT INTO accounts (username, password_hash, role, display_name, enabled)
SELECT '0362882882', '$2a$10$xzZKd49NsDH/7Db4uythiuVnIwjqa2Glj8gIxvAbwec3ap8iu4C9i', 'ROLE_DRIVER', 'Vũ Văn Trung', TRUE
    WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE username = '0362882882');