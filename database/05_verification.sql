-- =====================================================================
-- UrbanSync — 05_verification.sql
-- STEP 5: read-only checks. Every row should report PASS.
--   mysql -u root -p urbansync < database/05_verification.sql
-- =====================================================================

SELECT 'Required tables present (17)' AS check_name,
       CASE WHEN COUNT(*) = 17 THEN 'PASS' ELSE CONCAT('FAIL (found ', COUNT(*), ')') END AS result
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('city_zones','users','password_reset_tokens','roads','traffic_readings',
                     'incidents','incident_history','resources','resource_assignments',
                     'complaints','complaint_history','alerts','alert_reads','activity_logs',
                     'scenario_definitions','scenario_runs','app_settings')

UNION ALL
SELECT 'Zones seeded (9)',
       CASE WHEN (SELECT COUNT(*) FROM city_zones) = 9 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Roads seeded (16)',
       CASE WHEN (SELECT COUNT(*) FROM roads) = 16 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Traffic readings seeded (>= 448)',
       CASE WHEN (SELECT COUNT(*) FROM traffic_readings) >= 448 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Resources seeded (25)',
       CASE WHEN (SELECT COUNT(*) FROM resources) = 25 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Incidents seeded (>= 22)',
       CASE WHEN (SELECT COUNT(*) FROM incidents) >= 22 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Scenario definitions (6)',
       CASE WHEN (SELECT COUNT(*) FROM scenario_definitions) = 6 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Application settings (5)',
       CASE WHEN (SELECT COUNT(*) FROM app_settings) = 5 THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'At least one active ADMIN account',
       CASE WHEN (SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND active) >= 1
            THEN 'PASS' ELSE 'FAIL (run 04_demo_users.sql or create an admin - see database/README.md)' END

UNION ALL
SELECT 'All password hashes are BCrypt',
       CASE WHEN (SELECT COUNT(*) FROM users WHERE password_hash NOT LIKE '$2%$%') = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Every ASSIGNED resource has exactly one open assignment',
       CASE WHEN (SELECT COUNT(*) FROM resources r
                  WHERE r.status = 'ASSIGNED'
                    AND (SELECT COUNT(*) FROM resource_assignments a
                         WHERE a.resource_id = r.id AND a.released_at IS NULL) <> 1) = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'No open assignment on a non-ASSIGNED resource',
       CASE WHEN (SELECT COUNT(*) FROM resource_assignments a JOIN resources r ON r.id = a.resource_id
                  WHERE a.released_at IS NULL AND r.status <> 'ASSIGNED') = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Every incident has history',
       CASE WHEN (SELECT COUNT(*) FROM incidents i
                  WHERE NOT EXISTS (SELECT 1 FROM incident_history h WHERE h.incident_id = i.id)) = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Complaints belong to RESIDENT accounts',
       CASE WHEN (SELECT COUNT(*) FROM complaints c JOIN users u ON u.id = c.resident_id
                  WHERE u.role <> 'RESIDENT') = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Resolved incidents have resolved_at',
       CASE WHEN (SELECT COUNT(*) FROM incidents
                  WHERE status IN ('RESOLVED','CLOSED','CANCELLED') AND resolved_at IS NULL) = 0
            THEN 'PASS' ELSE 'FAIL' END

UNION ALL
SELECT 'Closed roads carry no traffic',
       CASE WHEN (SELECT COUNT(*) FROM roads WHERE status = 'CLOSED' AND current_volume_vph > 0) = 0
            THEN 'PASS' ELSE 'FAIL' END;

-- Informational summary (not pass/fail)
SELECT 'users' AS table_name, COUNT(*) AS row_count FROM users
UNION ALL SELECT 'complaints', COUNT(*) FROM complaints
UNION ALL SELECT 'alerts', COUNT(*) FROM alerts
UNION ALL SELECT 'activity_logs', COUNT(*) FROM activity_logs
UNION ALL SELECT 'scenario_runs', COUNT(*) FROM scenario_runs;
