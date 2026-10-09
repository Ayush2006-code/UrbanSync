-- =====================================================================
-- UrbanSync — 06_reset_demo_data.sql   (OPTIONAL, DESTRUCTIVE)
--
-- Drops ONLY the 17 UrbanSync tables in the currently selected
-- database, so that 01-04 can be loaded again from scratch.
-- It never drops a database and never touches other tables.
--
-- Safety guard: the script stops immediately unless the selected
-- database name starts with "urbansync" (e.g. urbansync, urbansync_test).
--
-- Run as an account with DROP privilege (e.g. root):
--   mysql -u root -p urbansync < database/06_reset_demo_data.sql
-- =====================================================================

CREATE TEMPORARY TABLE _urbansync_reset_guard (ok TINYINT NOT NULL);
-- Fails (column cannot be NULL) when the selected database is not an UrbanSync database.
INSERT INTO _urbansync_reset_guard (ok) VALUES ((SELECT IF(DATABASE() LIKE 'urbansync%', 1, NULL)));
DROP TEMPORARY TABLE _urbansync_reset_guard;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS alert_reads;
DROP TABLE IF EXISTS alerts;
DROP TABLE IF EXISTS activity_logs;
DROP TABLE IF EXISTS scenario_runs;
DROP TABLE IF EXISTS scenario_definitions;
DROP TABLE IF EXISTS complaint_history;
DROP TABLE IF EXISTS complaints;
DROP TABLE IF EXISTS resource_assignments;
DROP TABLE IF EXISTS resources;
DROP TABLE IF EXISTS incident_history;
DROP TABLE IF EXISTS incidents;
DROP TABLE IF EXISTS traffic_readings;
DROP TABLE IF EXISTS roads;
DROP TABLE IF EXISTS password_reset_tokens;
DROP TABLE IF EXISTS app_settings;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS city_zones;

SET FOREIGN_KEY_CHECKS = 1;

SELECT CONCAT('UrbanSync tables dropped from ', DATABASE(), '. Now run database/init_all.sql.') AS status;
