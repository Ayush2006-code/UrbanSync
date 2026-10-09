-- =====================================================================
-- UrbanSync — 02_indexes.sql
-- STEP 2: secondary indexes for the application's filter, sort and
-- dashboard queries. (InnoDB already indexes primary keys, UNIQUE
-- constraints and foreign-key columns.)
-- =====================================================================

-- Incidents: list filters (status/severity/zone) and trend charts (created_at)
CREATE INDEX idx_incidents_status_severity ON incidents (status, severity);
CREATE INDEX idx_incidents_zone_status     ON incidents (zone_id, status);
CREATE INDEX idx_incidents_created         ON incidents (created_at);
CREATE INDEX idx_incidents_resolved        ON incidents (resolved_at);

CREATE INDEX idx_ihist_incident_created    ON incident_history (incident_id, created_at);

-- Resources: readiness by status and type
CREATE INDEX idx_resources_status_type     ON resources (status, resource_type);

-- Assignments: history by incident / resource
CREATE INDEX idx_assign_incident_released  ON resource_assignments (incident_id, released_at);
CREATE INDEX idx_assign_resource_assigned  ON resource_assignments (resource_id, assigned_at);

-- Traffic: trends per road and city-wide
CREATE INDEX idx_readings_road_time        ON traffic_readings (road_id, recorded_at);
CREATE INDEX idx_readings_time             ON traffic_readings (recorded_at);
CREATE INDEX idx_roads_status              ON roads (status);

-- Complaints: resident's own list, staff filters
CREATE INDEX idx_complaints_resident_time  ON complaints (resident_id, created_at);
CREATE INDEX idx_complaints_status_time    ON complaints (status, created_at);
CREATE INDEX idx_complaints_zone_status    ON complaints (zone_id, status);
CREATE INDEX idx_chist_complaint_created   ON complaint_history (complaint_id, created_at);

-- Alerts and activity
CREATE INDEX idx_alerts_audience_active    ON alerts (audience, active, created_at);
CREATE INDEX idx_activity_created          ON activity_logs (created_at);
CREATE INDEX idx_activity_entity           ON activity_logs (entity_type, entity_id);

-- Simulation history
CREATE INDEX idx_runs_created              ON scenario_runs (created_at);
CREATE INDEX idx_runs_scenario_created     ON scenario_runs (scenario_code, created_at);

-- Password reset lookups / cleanup
CREATE INDEX idx_reset_expires             ON password_reset_tokens (expires_at);
