--liquibase formatted sql

--changeset trunganhcar:005-add-legacy-admin-marker dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME = 'legacy_admin'
ALTER TABLE drivers ADD COLUMN legacy_admin BIT NOT NULL DEFAULT 0;

--changeset trunganhcar:005-mark-legacy-admins dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME = 'role'
-- Keep these rows so historical trips retain their original driver references.
UPDATE drivers SET legacy_admin = TRUE, is_active = FALSE WHERE role = 'ROLE_ADMIN';

--changeset trunganhcar:005-drop-legacy-credentials dbms:mysql,mariadb
--preconditions onFail:MARK_RAN onError:HALT
--precondition-sql-check expectedResult:2 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'drivers' AND COLUMN_NAME IN ('password', 'role')
ALTER TABLE drivers DROP COLUMN password, DROP COLUMN role;
