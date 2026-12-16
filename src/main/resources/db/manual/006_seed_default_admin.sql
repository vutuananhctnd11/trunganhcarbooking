-- Run against the intended database after Liquibase creates accounts.
-- This script leaves an existing username and its password unchanged.
INSERT INTO accounts (username, password_hash, role, display_name, enabled)
SELECT 'admin1107', '$2a$10$P.4wyJNzrfs6VHgKAPhOi.R2uKzcGFLz45sddmuwgQ06B6lXkISAa', 'ROLE_ADMIN', 'Admin', TRUE
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE username = 'admin1107');
