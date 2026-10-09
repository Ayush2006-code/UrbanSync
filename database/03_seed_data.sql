-- =====================================================================
-- UrbanSync — 03_seed_data.sql
-- STEP 3: demo city master data and operational records for the
-- fictional city "Nova Meridian". Contains NO user accounts and NO
-- personal data (actor columns are NULL = recorded by the system).
--
-- Timestamps are relative to NOW() so dashboards and trend charts
-- show recent activity whenever the script is loaded.
-- Explicit ids keep foreign-key relationships deterministic; the
-- script must be run on freshly created (empty) tables.
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- Zones (schematic grid: 3 columns x 3 rows on a 100 x 76 canvas)
-- ---------------------------------------------------------------------
INSERT INTO city_zones
 (id, code, name, zone_type, population, area_sq_km, critical_facilities,
  drainage_index, power_backup_index, water_storage_ml, water_demand_mld,
  grid_x, grid_y, grid_w, grid_h)
VALUES
 (1, 'Z01', 'Riverside',                 'RESIDENTIAL', 142000, 18.40,  6, 42, 55,  24.00, 26.50,  3,  2, 28, 21),
 (2, 'Z02', 'University Quarter',        'MIXED',        61000,  9.80,  5, 70, 78,  14.00, 12.00, 36,  2, 28, 21),
 (3, 'Z03', 'Eastport Industrial',       'INDUSTRIAL',   38000, 22.60,  9, 58, 82,  40.00, 31.00, 69,  2, 28, 21),
 (4, 'Z04', 'Hillcrest',                 'RESIDENTIAL',  97000, 15.10,  4, 74, 48,  22.00, 18.20,  3, 27, 28, 21),
 (5, 'Z05', 'Central Business District', 'COMMERCIAL',   85000,  7.30, 12, 61, 88,  15.00, 21.50, 36, 27, 28, 21),
 (6, 'Z06', 'Harbourfront',              'MIXED',        54000, 11.20,  7, 35, 64,   8.00, 11.80, 69, 27, 28, 21),
 (7, 'Z07', 'Sunnyvale South',           'RESIDENTIAL', 118000, 20.50,  5, 52, 40,  20.00, 22.00,  3, 52, 28, 21),
 (8, 'Z08', 'Civic Centre',              'CIVIC',        23000,  5.40, 14, 80, 92,   6.00,  5.60, 36, 52, 28, 21),
 (9, 'Z09', 'Greenfield Tech Park',      'COMMERCIAL',   46000, 12.90,  3, 85, 90,  12.00,  9.40, 69, 52, 28, 21);

-- ---------------------------------------------------------------------
-- Roads (from_zone = to_zone means an internal road of that zone)
-- ---------------------------------------------------------------------
INSERT INTO roads
 (id, code, name, road_type, from_zone_id, to_zone_id, lanes, capacity_vph,
  current_volume_vph, avg_speed_kmph, speed_limit_kmph, status, status_reason)
VALUES
 ( 1, 'R01', 'Ring Road North',      'ARTERIAL',  1, 2, 4, 3600, 2300, 38.0, 60, 'OPEN', NULL),
 ( 2, 'R02', 'Ring Road East',       'ARTERIAL',  2, 3, 4, 3600, 2050, 42.0, 60, 'OPEN', NULL),
 ( 3, 'R03', 'Meridian Avenue',      'ARTERIAL',  2, 5, 6, 5400, 4860, 14.5, 50, 'OPEN', NULL),
 ( 4, 'R04', 'Harbour Link',         'ARTERIAL',  5, 6, 4, 3600, 2950, 22.0, 50, 'OPEN', NULL),
 ( 5, 'R05', 'Riverside Drive',      'COLLECTOR', 1, 4, 2, 1600,  690, 36.0, 40, 'OPEN', NULL),
 ( 6, 'R06', 'Hillcrest Boulevard',  'ARTERIAL',  4, 5, 4, 3200, 2650, 21.0, 50, 'OPEN', NULL),
 ( 7, 'R07', 'Civic Way',            'ARTERIAL',  5, 8, 4, 3600, 2100, 33.0, 50, 'OPEN', NULL),
 ( 8, 'R08', 'Southern Expressway',  'HIGHWAY',   7, 8, 6, 6000, 3300, 72.0, 90, 'OPEN', NULL),
 ( 9, 'R09', 'Tech Park Expressway', 'HIGHWAY',   8, 9, 6, 6000, 2700, 81.0, 90, 'OPEN', NULL),
 (10, 'R10', 'Industrial Corridor',  'HIGHWAY',   3, 6, 6, 5800, 4120, 48.0, 80, 'OPEN', NULL),
 (11, 'R11', 'Sunnyvale Road',       'COLLECTOR', 4, 7, 2, 1600, 1180, 24.0, 40, 'OPEN', NULL),
 (12, 'R12', 'Port Access Road',     'COLLECTOR', 6, 9, 3, 2400, 1250, 34.0, 50, 'RESTRICTED', 'Lane closure for berth works'),
 (13, 'R13', 'Market Street',        'LOCAL',     5, 5, 2, 1200, 1050, 11.0, 30, 'OPEN', NULL),
 (14, 'R14', 'Campus Loop',          'LOCAL',     2, 2, 2, 1000,  420, 26.0, 30, 'OPEN', NULL),
 (15, 'R15', 'Dockside Lane',        'LOCAL',     6, 6, 2,  900,  380, 19.0, 30, 'OPEN', NULL),
 (16, 'R16', 'Riverside Promenade',  'LOCAL',     1, 1, 2,  900,    0,  0.0, 30, 'CLOSED', 'Embankment repair after monsoon damage');

-- Traffic history: two deterministic readings per road per day for 14 days.
-- Volumes vary between 78% and 98% of the current volume using a fixed
-- arithmetic pattern (no random values). Riverside Promenade was open until
-- three days ago.
INSERT INTO traffic_readings (road_id, volume_vph, avg_speed_kmph, road_status, note, recorded_at)
SELECT r.id,
       CASE WHEN r.id = 16 AND d.n < 3 THEN 0
            WHEN r.id = 16 THEN 520 + MOD(d.n * 37, 90)
            ELSE ROUND(r.current_volume_vph * (0.78 + MOD(r.id * 7 + d.n * 5 + h.n, 11) / 50))
       END AS volume_vph,
       CASE WHEN r.id = 16 AND d.n < 3 THEN 0
            WHEN r.id = 16 THEN 24.0
            ELSE ROUND(r.speed_limit_kmph * GREATEST(0.15,
                   1 - 0.85 * (r.current_volume_vph * (0.78 + MOD(r.id * 7 + d.n * 5 + h.n, 11) / 50)) / r.capacity_vph), 1)
       END AS avg_speed_kmph,
       CASE WHEN r.id = 16 AND d.n < 3 THEN 'CLOSED'
            WHEN r.id = 16 THEN 'OPEN'
            ELSE r.status
       END AS road_status,
       'Sensor import' AS note,
       NOW() - INTERVAL d.n DAY - INTERVAL h.n HOUR AS recorded_at
FROM roads r
CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
            UNION ALL SELECT 10 UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13) AS d
CROSS JOIN (SELECT 2 AS n UNION ALL SELECT 10) AS h;

-- ---------------------------------------------------------------------
-- Resources (status must agree with the active assignments below)
-- ---------------------------------------------------------------------
INSERT INTO resources (id, code, name, resource_type, status, home_zone_id, crew_size, last_maintenance_at, notes)
VALUES
 ( 1, 'AMB-01', 'Ambulance Alpha',          'AMBULANCE',         'ASSIGNED',    5, 3, NOW() - INTERVAL 40 DAY, NULL),
 ( 2, 'AMB-02', 'Ambulance Bravo',          'AMBULANCE',         'AVAILABLE',   1, 3, NOW() - INTERVAL 25 DAY, NULL),
 ( 3, 'AMB-03', 'Ambulance Charlie',        'AMBULANCE',         'ASSIGNED',    4, 3, NOW() - INTERVAL 60 DAY, NULL),
 ( 4, 'AMB-04', 'Ambulance Delta',          'AMBULANCE',         'AVAILABLE',   7, 3, NOW() - INTERVAL 12 DAY, NULL),
 ( 5, 'AMB-05', 'Ambulance Echo',           'AMBULANCE',         'MAINTENANCE', 8, 3, NOW() - INTERVAL 1 DAY,  'Brake system service'),
 ( 6, 'AMB-06', 'Ambulance Foxtrot',        'AMBULANCE',         'AVAILABLE',   9, 3, NOW() - INTERVAL 33 DAY, NULL),
 ( 7, 'FIR-01', 'Fire Engine 1',            'FIRE_ENGINE',       'ASSIGNED',    5, 6, NOW() - INTERVAL 50 DAY, NULL),
 ( 8, 'FIR-02', 'Fire Engine 2',            'FIRE_ENGINE',       'ASSIGNED',    3, 6, NOW() - INTERVAL 70 DAY, NULL),
 ( 9, 'FIR-03', 'Fire Engine 3',            'FIRE_ENGINE',       'AVAILABLE',   1, 6, NOW() - INTERVAL 20 DAY, NULL),
 (10, 'FIR-04', 'Fire Engine 4',            'FIRE_ENGINE',       'AVAILABLE',   7, 6, NOW() - INTERVAL 45 DAY, NULL),
 (11, 'FIR-05', 'Fire Engine 5',            'FIRE_ENGINE',       'AVAILABLE',   6, 6, NOW() - INTERVAL 15 DAY, NULL),
 (12, 'POL-01', 'Police Unit 1',            'POLICE_UNIT',       'AVAILABLE',   5, 2, NOW() - INTERVAL 30 DAY, NULL),
 (13, 'POL-02', 'Police Unit 2',            'POLICE_UNIT',       'ASSIGNED',    4, 2, NOW() - INTERVAL 22 DAY, NULL),
 (14, 'POL-03', 'Police Unit 3',            'POLICE_UNIT',       'AVAILABLE',   1, 2, NOW() - INTERVAL 18 DAY, NULL),
 (15, 'POL-04', 'Police Unit 4',            'POLICE_UNIT',       'AVAILABLE',   6, 2, NOW() - INTERVAL 41 DAY, NULL),
 (16, 'POL-05', 'Police Unit 5',            'POLICE_UNIT',       'ASSIGNED',    2, 2, NOW() - INTERVAL 9 DAY,  NULL),
 (17, 'POL-06', 'Police Unit 6',            'POLICE_UNIT',       'OFFLINE',     8, 2, NOW() - INTERVAL 90 DAY, 'Vehicle awaiting replacement'),
 (18, 'UTL-01', 'Water Utility Team A',     'UTILITY_TEAM',      'ASSIGNED',    1, 5, NOW() - INTERVAL 14 DAY, NULL),
 (19, 'UTL-02', 'Power Utility Team B',     'UTILITY_TEAM',      'AVAILABLE',   7, 4, NOW() - INTERVAL 28 DAY, NULL),
 (20, 'UTL-03', 'Road Maintenance Team C',  'UTILITY_TEAM',      'AVAILABLE',   3, 6, NOW() - INTERVAL 35 DAY, NULL),
 (21, 'UTL-04', 'Drainage Team D',          'UTILITY_TEAM',      'MAINTENANCE', 6, 5, NOW() - INTERVAL 2 DAY,  'Pump overhaul'),
 (22, 'UTL-05', 'Power Utility Team E',     'UTILITY_TEAM',      'AVAILABLE',   9, 4, NOW() - INTERVAL 19 DAY, NULL),
 (23, 'ESU-01', 'Emergency Support Unit 1', 'EMERGENCY_SUPPORT', 'AVAILABLE',   8, 8, NOW() - INTERVAL 26 DAY, NULL),
 (24, 'ESU-02', 'Emergency Support Unit 2', 'EMERGENCY_SUPPORT', 'AVAILABLE',   4, 8, NOW() - INTERVAL 37 DAY, NULL),
 (25, 'ESU-03', 'Emergency Support Unit 3', 'EMERGENCY_SUPPORT', 'AVAILABLE',   6, 8, NOW() - INTERVAL 11 DAY, NULL);

-- ---------------------------------------------------------------------
-- Incidents: 10 active + 12 historical (for 30-day trends)
-- ---------------------------------------------------------------------
INSERT INTO incidents
 (id, reference_code, title, description, category, severity, urgency, affected_people,
  status, zone_id, road_id, location_note, reported_by, created_at, resolved_at)
VALUES
 ( 1, 'INC-00001', 'Warehouse fire on Market Street',
      'Fire in a three-storey textile warehouse; smoke spreading to adjoining shops.',
      'FIRE', 'CRITICAL', 5, 40, 'IN_PROGRESS', 5, 13, 'Market Street, block 7', NULL, NOW() - INTERVAL 3 HOUR, NULL),
 ( 2, 'INC-00002', 'Flooded underpass near Harbour Link',
      'Underpass flooded to 0.6 m after drainage backflow; vehicles stranded.',
      'FLOOD', 'HIGH', 4, 120, 'ACKNOWLEDGED', 6, 4, 'Harbour Link underpass', NULL, NOW() - INTERVAL 5 HOUR, NULL),
 ( 3, 'INC-00003', 'Multi-vehicle collision on Hillcrest Boulevard',
      'Four-vehicle collision blocking two inbound lanes; injuries reported.',
      'ACCIDENT', 'HIGH', 5, 8, 'DISPATCHED', 4, 6, 'Hillcrest Blvd near exit 3', NULL, NOW() - INTERVAL 90 MINUTE, NULL),
 ( 4, 'INC-00004', 'Water main burst, Riverside sector 4',
      'A 600 mm trunk main has burst; supply interrupted to sector 4.',
      'WATER', 'HIGH', 3, 2500, 'IN_PROGRESS', 1, NULL, 'Sector 4 pumping line', NULL, NOW() - INTERVAL 20 HOUR, NULL),
 ( 5, 'INC-00005', 'Break-in reported at campus laboratory',
      'Security reported forced entry into a chemistry laboratory store.',
      'CRIME', 'MEDIUM', 3, 0, 'DISPATCHED', 2, NULL, 'Science block B', NULL, NOW() - INTERVAL 7 HOUR, NULL),
 ( 6, 'INC-00006', 'Transformer overload, Sunnyvale South',
      'Distribution transformer tripping repeatedly during evening peak.',
      'POWER', 'HIGH', 4, 4200, 'REPORTED', 7, NULL, 'Substation SS-14', NULL, NOW() - INTERVAL 40 MINUTE, NULL),
 ( 7, 'INC-00007', 'Medical emergency at Civic Centre plaza',
      'Visitor collapsed near the main fountain; bystander CPR in progress.',
      'MEDICAL', 'CRITICAL', 5, 1, 'REPORTED', 8, NULL, 'Civic Centre plaza', NULL, NOW() - INTERVAL 15 MINUTE, NULL),
 ( 8, 'INC-00008', 'Pothole cluster on Southern Expressway',
      'Series of deep potholes in the fast lane after heavy rain.',
      'INFRASTRUCTURE', 'MEDIUM', 2, 0, 'ACKNOWLEDGED', 7, 8, 'Southbound km 4.2', NULL, NOW() - INTERVAL 2 DAY, NULL),
 ( 9, 'INC-00009', 'Streetlight outage on Port Access Road',
      'Twelve consecutive streetlights not working.',
      'INFRASTRUCTURE', 'LOW', 2, 0, 'REPORTED', 6, 12, 'Gate 2 to Gate 4', NULL, NOW() - INTERVAL 1 DAY, NULL),
 (10, 'INC-00010', 'Chemical odour reported near Eastport depot',
      'Multiple reports of a strong solvent odour near the logistics depot.',
      'OTHER', 'MEDIUM', 3, 60, 'ACKNOWLEDGED', 3, NULL, 'Depot road east gate', NULL, NOW() - INTERVAL 9 HOUR, NULL),
 (11, 'INC-00011', 'Kitchen fire in Hillcrest apartment',
      'Contained kitchen fire; one unit evacuated.',
      'FIRE', 'MEDIUM', 3, 4, 'RESOLVED', 4, NULL, NULL, NULL, NOW() - INTERVAL 2 DAY - INTERVAL 5 HOUR, NOW() - INTERVAL 2 DAY - INTERVAL 2 HOUR),
 (12, 'INC-00012', 'Two-car collision at Ring Road North',
      'Minor collision, lane cleared after recovery.',
      'ACCIDENT', 'MEDIUM', 4, 3, 'CLOSED', 1, 1, NULL, NULL, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY + INTERVAL 2 HOUR),
 (13, 'INC-00013', 'Cardiac arrest at Tech Park office',
      'Patient stabilised and transported.',
      'MEDICAL', 'HIGH', 5, 1, 'RESOLVED', 9, NULL, NULL, NULL, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY + INTERVAL 1 HOUR),
 (14, 'INC-00014', 'Waterlogging on Sunnyvale Road',
      'Standing water after storm; pumps deployed.',
      'FLOOD', 'MEDIUM', 3, 300, 'RESOLVED', 7, 11, NULL, NULL, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 5 DAY - INTERVAL 14 HOUR),
 (15, 'INC-00015', 'Power outage in University Quarter',
      'Feeder fault restored after cable repair.',
      'POWER', 'HIGH', 4, 3000, 'RESOLVED', 2, NULL, NULL, NULL, NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 8 DAY + INTERVAL 6 HOUR),
 (16, 'INC-00016', 'Vandalism at Harbourfront bus shelter',
      'Glass panels broken; shelter made safe.',
      'CRIME', 'LOW', 1, 0, 'CLOSED', 6, NULL, NULL, NULL, NOW() - INTERVAL 10 DAY, NOW() - INTERVAL 9 DAY),
 (17, 'INC-00017', 'Gas leak in Central Business District',
      'Leak isolated; two buildings ventilated.',
      'OTHER', 'HIGH', 5, 200, 'RESOLVED', 5, NULL, NULL, NULL, NOW() - INTERVAL 12 DAY, NOW() - INTERVAL 12 DAY + INTERVAL 4 HOUR),
 (18, 'INC-00018', 'Fallen tree blocking Riverside Drive',
      'Tree removed by road maintenance team.',
      'INFRASTRUCTURE', 'MEDIUM', 3, 0, 'RESOLVED', 1, 5, NULL, NULL, NOW() - INTERVAL 15 DAY, NOW() - INTERVAL 15 DAY + INTERVAL 5 HOUR),
 (19, 'INC-00019', 'Pipeline leak in Eastport',
      'Low-pressure leak repaired.',
      'WATER', 'MEDIUM', 2, 150, 'CLOSED', 3, NULL, NULL, NULL, NOW() - INTERVAL 18 DAY, NOW() - INTERVAL 17 DAY),
 (20, 'INC-00020', 'Hit-and-run on Civic Way',
      'Pedestrian injured; police investigation opened.',
      'ACCIDENT', 'HIGH', 4, 1, 'RESOLVED', 8, 7, NULL, NULL, NOW() - INTERVAL 21 DAY, NOW() - INTERVAL 21 DAY + INTERVAL 3 HOUR),
 (21, 'INC-00021', 'Fire alarm at Greenfield office',
      'Alarm triggered by maintenance work; no fire.',
      'FIRE', 'LOW', 1, 0, 'CANCELLED', 9, NULL, NULL, NULL, NOW() - INTERVAL 24 DAY, NOW() - INTERVAL 24 DAY + INTERVAL 1 HOUR),
 (22, 'INC-00022', 'Elderly resident fall in Hillcrest',
      'Patient transported to hospital.',
      'MEDICAL', 'MEDIUM', 4, 1, 'RESOLVED', 4, NULL, NULL, NULL, NOW() - INTERVAL 27 DAY, NOW() - INTERVAL 27 DAY + INTERVAL 2 HOUR);

-- Incident history: a CREATED entry for every incident ...
INSERT INTO incident_history (incident_id, actor_id, action, from_value, to_value, note, created_at)
SELECT id, NULL, 'CREATED', NULL, 'REPORTED', 'Recorded by system import', created_at FROM incidents;

-- ... and the status transitions of the active incidents.
INSERT INTO incident_history (incident_id, actor_id, action, from_value, to_value, note, created_at)
VALUES
 (1, NULL, 'STATUS_CHANGED', 'REPORTED',     'ACKNOWLEDGED', NULL, NOW() - INTERVAL 170 MINUTE),
 (1, NULL, 'STATUS_CHANGED', 'ACKNOWLEDGED', 'DISPATCHED',   NULL, NOW() - INTERVAL 165 MINUTE),
 (1, NULL, 'STATUS_CHANGED', 'DISPATCHED',   'IN_PROGRESS',  'Crews on scene', NOW() - INTERVAL 150 MINUTE),
 (2, NULL, 'STATUS_CHANGED', 'REPORTED',     'ACKNOWLEDGED', NULL, NOW() - INTERVAL 290 MINUTE),
 (3, NULL, 'STATUS_CHANGED', 'REPORTED',     'DISPATCHED',   NULL, NOW() - INTERVAL 80 MINUTE),
 (4, NULL, 'STATUS_CHANGED', 'REPORTED',     'IN_PROGRESS',  'Isolation valves closed', NOW() - INTERVAL 18 HOUR),
 (5, NULL, 'STATUS_CHANGED', 'REPORTED',     'DISPATCHED',   NULL, NOW() - INTERVAL 6 HOUR),
 (8, NULL, 'STATUS_CHANGED', 'REPORTED',     'ACKNOWLEDGED', NULL, NOW() - INTERVAL 40 HOUR),
 (10, NULL, 'STATUS_CHANGED', 'REPORTED',    'ACKNOWLEDGED', NULL, NOW() - INTERVAL 8 HOUR);

-- ---------------------------------------------------------------------
-- Resource assignments (active ones match resources with status ASSIGNED)
-- ---------------------------------------------------------------------
INSERT INTO resource_assignments (resource_id, incident_id, assigned_by, assigned_at, released_at, released_by, release_note)
VALUES
 ( 1,  1, NULL, NOW() - INTERVAL 165 MINUTE, NULL, NULL, NULL),
 ( 7,  1, NULL, NOW() - INTERVAL 165 MINUTE, NULL, NULL, NULL),
 ( 8,  1, NULL, NOW() - INTERVAL 160 MINUTE, NULL, NULL, NULL),
 ( 3,  3, NULL, NOW() - INTERVAL 80 MINUTE,  NULL, NULL, NULL),
 (13,  3, NULL, NOW() - INTERVAL 80 MINUTE,  NULL, NULL, NULL),
 (16,  5, NULL, NOW() - INTERVAL 6 HOUR,     NULL, NULL, NULL),
 (18,  4, NULL, NOW() - INTERVAL 18 HOUR,    NULL, NULL, NULL),
 ( 9, 11, NULL, NOW() - INTERVAL 2 DAY - INTERVAL 5 HOUR, NOW() - INTERVAL 2 DAY - INTERVAL 2 HOUR, NULL, 'Fire extinguished'),
 ( 2, 12, NULL, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY + INTERVAL 2 HOUR, NULL, 'Patients discharged on scene'),
 (14, 12, NULL, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY + INTERVAL 2 HOUR, NULL, 'Traffic cleared'),
 ( 6, 13, NULL, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY + INTERVAL 1 HOUR, NULL, 'Patient handed over'),
 (19, 15, NULL, NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 8 DAY + INTERVAL 6 HOUR, NULL, 'Supply restored'),
 ( 7, 17, NULL, NOW() - INTERVAL 12 DAY, NOW() - INTERVAL 12 DAY + INTERVAL 4 HOUR, NULL, 'Area declared safe'),
 (12, 20, NULL, NOW() - INTERVAL 21 DAY, NOW() - INTERVAL 21 DAY + INTERVAL 3 HOUR, NULL, 'Scene released'),
 ( 4, 20, NULL, NOW() - INTERVAL 21 DAY, NOW() - INTERVAL 21 DAY + INTERVAL 1 HOUR, NULL, 'Patient handed over');

INSERT INTO incident_history (incident_id, actor_id, action, from_value, to_value, note, created_at)
SELECT ra.incident_id, NULL, 'RESOURCE_ASSIGNED', NULL, r.code, NULL, ra.assigned_at
FROM resource_assignments ra JOIN resources r ON r.id = ra.resource_id;

INSERT INTO incident_history (incident_id, actor_id, action, from_value, to_value, note, created_at)
SELECT ra.incident_id, NULL, 'RESOURCE_RELEASED', r.code, NULL, ra.release_note, ra.released_at
FROM resource_assignments ra JOIN resources r ON r.id = ra.resource_id
WHERE ra.released_at IS NOT NULL;

-- ---------------------------------------------------------------------
-- Alerts
-- ---------------------------------------------------------------------
INSERT INTO alerts (id, title, message, severity, audience, zone_id, source_type, source_id, active, created_by, created_at, expires_at)
VALUES
 (1, 'Critical incident: warehouse fire',
     'INC-00001 is CRITICAL. Three units deployed to Market Street.',
     'CRITICAL', 'STAFF', 5, 'INCIDENT', 1, TRUE, NULL, NOW() - INTERVAL 170 MINUTE, NULL),
 (2, 'Avoid Market Street',
     'Emergency services are operating on Market Street. Please use Civic Way or Meridian Avenue.',
     'WARNING', 'PUBLIC', 5, 'INCIDENT', 1, TRUE, NULL, NOW() - INTERVAL 160 MINUTE, NULL),
 (3, 'Riverside Promenade closed',
     'Riverside Promenade is closed for embankment repair until further notice.',
     'INFO', 'PUBLIC', 1, 'TRAFFIC', 16, TRUE, NULL, NOW() - INTERVAL 3 DAY, NULL),
 (4, 'Severe congestion on Meridian Avenue',
     'Meridian Avenue is running at 90% of capacity.',
     'WARNING', 'STAFF', 2, 'TRAFFIC', 3, TRUE, NULL, NOW() - INTERVAL 2 HOUR, NULL),
 (5, 'Water supply disruption in Riverside sector 4',
     'Supply is interrupted while a burst main is repaired. Water tankers are stationed at the community hall.',
     'WARNING', 'PUBLIC', 1, 'INCIDENT', 4, TRUE, NULL, NOW() - INTERVAL 19 HOUR, NULL),
 (6, 'Utility team readiness below target',
     'Only 3 of 5 utility teams are available (target 70%).',
     'WARNING', 'STAFF', NULL, 'RESOURCE', NULL, TRUE, NULL, NOW() - INTERVAL 1 DAY, NULL),
 (7, 'Scheduled power maintenance, Sunnyvale South',
     'Planned maintenance on Saturday between 02:00 and 05:00. Short interruptions are expected.',
     'INFO', 'PUBLIC', 7, 'SYSTEM', NULL, TRUE, NULL, NOW() - INTERVAL 2 DAY, NULL),
 (8, 'Monsoon advisory',
     'Heavy rain is forecast this week. Avoid low-lying underpasses during downpours.',
     'INFO', 'PUBLIC', NULL, 'MANUAL', NULL, TRUE, NULL, NOW() - INTERVAL 3 DAY, NULL);

-- ---------------------------------------------------------------------
-- Scenario definitions (the simulation logic itself lives in Java)
-- ---------------------------------------------------------------------
INSERT INTO scenario_definitions (code, name, description, target_kind, default_parameters, enabled)
VALUES
 ('ROAD_CLOSURE', 'Road closure',
  'Closes one road and redistributes its traffic onto connected roads to estimate congestion and response delays.',
  'ROAD', JSON_OBJECT('durationHours', 6), TRUE),
 ('HEAVY_RAIN', 'Heavy rain',
  'Estimates flood risk per zone from rainfall and drainage capacity, with road capacity loss and resource demand.',
  'ZONE', JSON_OBJECT('rainfallMm', 120, 'durationHours', 6), TRUE),
 ('MAJOR_FIRE', 'Major fire',
  'Estimates the response units a fire of the given intensity needs and compares them with units that can reach the zone.',
  'ZONE', JSON_OBJECT('intensity', 3), TRUE),
 ('POWER_FAILURE', 'Power failure',
  'Estimates affected population, critical facilities without backup, signal outages and repair-crew demand.',
  'ZONE', JSON_OBJECT('durationHours', 8), TRUE),
 ('WATER_SHORTAGE', 'Water shortage',
  'Compares stored water with reduced supply to estimate days of reserve, deficits and tanker demand.',
  'ZONE', JSON_OBJECT('supplyReductionPct', 40, 'durationDays', 5), TRUE),
 ('MAJOR_ACCIDENT', 'Major accident',
  'Estimates casualty-driven unit demand, lane capacity loss and spill-over congestion for a serious road accident.',
  'ROAD', JSON_OBJECT('casualties', 6, 'lanesBlocked', 2), TRUE);

-- ---------------------------------------------------------------------
-- Application settings
-- ---------------------------------------------------------------------
INSERT INTO app_settings (setting_key, setting_value, value_type, label, description)
VALUES
 ('city_name',              'Nova Meridian', 'STRING',  'City name',
  'Display name of the city shown across the application.'),
 ('traffic_alert_ratio',    '0.85',          'DECIMAL', 'Traffic alert threshold',
  'Volume/capacity ratio at or above which a traffic update raises a staff alert (0.50 - 1.20).'),
 ('readiness_target_pct',   '70',            'INT',     'Resource readiness target (%)',
  'Readiness below this percentage is flagged on the dashboard (10 - 100).'),
 ('complaint_overdue_days', '7',             'INT',     'Complaint overdue after (days)',
  'Open complaints older than this are counted as overdue (1 - 60).'),
 ('base_response_minutes',  '12',            'INT',     'Base response time (minutes)',
  'Typical response time under normal traffic, used by simulations (3 - 60).');
