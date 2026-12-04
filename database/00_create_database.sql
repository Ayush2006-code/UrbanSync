-- =====================================================================
-- UrbanSync — 00_create_database.sql
-- STEP 0 (run ONCE, as a MySQL administrator such as root).
--
-- Creates the application database and a least-privilege application
-- account. BEFORE RUNNING: replace CHANGE_ME_local_password below with a
-- password of your own. Never commit the real password to Git.
--
--   mysql -u root -p < database/00_create_database.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS urbansync
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- Application account: data access only (no DDL, no access to other databases).
CREATE USER IF NOT EXISTS 'urbansync_app'@'localhost'
    IDENTIFIED BY 'CHANGE_ME_local_password';

GRANT SELECT, INSERT, UPDATE, DELETE ON urbansync.* TO 'urbansync_app'@'localhost';

FLUSH PRIVILEGES;

SELECT 'Database urbansync and user urbansync_app are ready.' AS status;
