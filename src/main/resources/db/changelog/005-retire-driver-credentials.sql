--liquibase formatted sql

--changeset trunganhcar:005-add-legacy-admin-marker dbms:mysql,mariadb
ALTER TABLE drivers ADD COLUMN legacy_admin BIT NOT NULL DEFAULT 0;

--changeset trunganhcar:005-mark-legacy-admins dbms:mysql,mariadb
-- Keep these rows so historical trips retain their original driver references.
UPDATE drivers SET legacy_admin = TRUE, is_active = FALSE WHERE role = 'ROLE_ADMIN';

--changeset trunganhcar:005-drop-legacy-credentials dbms:mysql,mariadb
ALTER TABLE drivers DROP COLUMN password, DROP COLUMN role;
