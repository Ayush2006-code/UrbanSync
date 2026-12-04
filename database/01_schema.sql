-- =====================================================================
-- UrbanSync — 01_schema.sql
-- STEP 1: creates all UrbanSync tables in the CURRENTLY SELECTED database.
-- Requires MySQL 8.0.16+ (CHECK constraints are enforced from 8.0.16).
--
-- Run against the urbansync database, e.g.
--   mysql -u root -p urbansync < database/01_schema.sql
-- (or run database/init_all.sql, which runs steps 1-5 in order).
--
-- The script fails if the tables already exist. To rebuild, run
-- 06_reset_demo_data.sql first (drops ONLY the UrbanSync tables).
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- City zones (the spatial units of the digital twin).
-- grid_* columns describe a SCHEMATIC layout on a 100 x 76 canvas;
-- they are illustrative and are not geographic coordinates.
-- ---------------------------------------------------------------------
CREATE TABLE city_zones (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    code                 VARCHAR(16)   NOT NULL,
    name                 VARCHAR(100)  NOT NULL,
    zone_type            VARCHAR(20)   NOT NULL,
    population           INT UNSIGNED  NOT NULL,
    area_sq_km           DECIMAL(7,2)  NOT NULL,
    critical_facilities  SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    drainage_index       TINYINT UNSIGNED  NOT NULL,
    power_backup_index   TINYINT UNSIGNED  NOT NULL,
    water_storage_ml     DECIMAL(8,2)  NOT NULL,
    water_demand_mld     DECIMAL(8,2)  NOT NULL,
    grid_x               SMALLINT UNSIGNED NOT NULL,
    grid_y               SMALLINT UNSIGNED NOT NULL,
    grid_w               SMALLINT UNSIGNED NOT NULL,
    grid_h               SMALLINT UNSIGNED NOT NULL,
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_zone_code UNIQUE (code),
    CONSTRAINT chk_zone_type CHECK (zone_type IN ('RESIDENTIAL','COMMERCIAL','INDUSTRIAL','MIXED','CIVIC')),
    CONSTRAINT chk_zone_drainage CHECK (drainage_index BETWEEN 0 AND 100),
    CONSTRAINT chk_zone_power CHECK (power_backup_index BETWEEN 0 AND 100),
    CONSTRAINT chk_zone_area CHECK (area_sq_km > 0),
    CONSTRAINT chk_zone_water CHECK (water_storage_ml >= 0 AND water_demand_mld > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Users. Role is stored server-side and never trusted from the browser.
-- Passwords are stored ONLY as BCrypt hashes.
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    email           VARCHAR(190)  NOT NULL,
    password_hash   VARCHAR(100)  NOT NULL,
    full_name       VARCHAR(120)  NOT NULL,
    role            VARCHAR(16)   NOT NULL,
    phone           VARCHAR(20)   NULL,
    home_zone_id    BIGINT        NULL,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    demo_account    BOOLEAN       NOT NULL DEFAULT FALSE,
    theme           VARCHAR(10)   NOT NULL DEFAULT 'system',
    compact_tables  BOOLEAN       NOT NULL DEFAULT FALSE,
    last_login_at   TIMESTAMP     NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN','PLANNER','RESIDENT')),
    CONSTRAINT chk_users_theme CHECK (theme IN ('system','light','dark')),
    CONSTRAINT fk_users_zone FOREIGN KEY (home_zone_id) REFERENCES city_zones (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Single-use password reset tokens. Only a SHA-256 hash of the token is stored.
CREATE TABLE password_reset_tokens (
    id          BIGINT     NOT NULL AUTO_INCREMENT,
    user_id     BIGINT     NOT NULL,
    token_hash  CHAR(64)   NOT NULL,
    expires_at  TIMESTAMP  NOT NULL,
    used_at     TIMESTAMP  NULL,
    created_at  TIMESTAMP  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_reset_token UNIQUE (token_hash),
    CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Roads and traffic
-- ---------------------------------------------------------------------
CREATE TABLE roads (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    code                VARCHAR(16)   NOT NULL,
    name                VARCHAR(120)  NOT NULL,
    road_type           VARCHAR(16)   NOT NULL,
    from_zone_id        BIGINT        NOT NULL,
    to_zone_id          BIGINT        NOT NULL,
    lanes               TINYINT UNSIGNED NOT NULL,
    capacity_vph        INT UNSIGNED  NOT NULL,
    current_volume_vph  INT UNSIGNED  NOT NULL DEFAULT 0,
    avg_speed_kmph      DECIMAL(5,1)  NOT NULL DEFAULT 0,
    speed_limit_kmph    SMALLINT UNSIGNED NOT NULL,
    status              VARCHAR(12)   NOT NULL DEFAULT 'OPEN',
    status_reason       VARCHAR(255)  NULL,
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_roads_code UNIQUE (code),
    CONSTRAINT chk_roads_type CHECK (road_type IN ('HIGHWAY','ARTERIAL','COLLECTOR','LOCAL')),
    CONSTRAINT chk_roads_status CHECK (status IN ('OPEN','RESTRICTED','CLOSED')),
    CONSTRAINT chk_roads_lanes CHECK (lanes BETWEEN 1 AND 12),
    CONSTRAINT chk_roads_capacity CHECK (capacity_vph > 0),
    CONSTRAINT chk_roads_speed CHECK (speed_limit_kmph BETWEEN 10 AND 140 AND avg_speed_kmph >= 0),
    CONSTRAINT fk_roads_from_zone FOREIGN KEY (from_zone_id) REFERENCES city_zones (id) ON DELETE RESTRICT,
    CONSTRAINT fk_roads_to_zone FOREIGN KEY (to_zone_id) REFERENCES city_zones (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Every traffic update is recorded here: this is both the audit trail and the trend source.
CREATE TABLE traffic_readings (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    road_id         BIGINT        NOT NULL,
    volume_vph      INT UNSIGNED  NOT NULL,
    avg_speed_kmph  DECIMAL(5,1)  NOT NULL,
    road_status     VARCHAR(12)   NOT NULL,
    note            VARCHAR(255)  NULL,
    recorded_by     BIGINT        NULL,
    recorded_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_readings_status CHECK (road_status IN ('OPEN','RESTRICTED','CLOSED')),
    CONSTRAINT fk_readings_road FOREIGN KEY (road_id) REFERENCES roads (id) ON DELETE CASCADE,
    CONSTRAINT fk_readings_user FOREIGN KEY (recorded_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Incidents
-- ---------------------------------------------------------------------
CREATE TABLE incidents (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    reference_code   VARCHAR(48)   NOT NULL,
    title            VARCHAR(160)  NOT NULL,
    description      TEXT          NOT NULL,
    category         VARCHAR(20)   NOT NULL,
    severity         VARCHAR(10)   NOT NULL,
    urgency          TINYINT UNSIGNED NOT NULL,
    affected_people  INT UNSIGNED  NOT NULL DEFAULT 0,
    status           VARCHAR(16)   NOT NULL DEFAULT 'REPORTED',
    zone_id          BIGINT        NOT NULL,
    road_id          BIGINT        NULL,
    location_note    VARCHAR(255)  NULL,
    reported_by      BIGINT        NULL,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at      TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_incidents_ref UNIQUE (reference_code),
    CONSTRAINT chk_incidents_category CHECK (category IN
        ('FIRE','MEDICAL','ACCIDENT','CRIME','FLOOD','POWER','WATER','INFRASTRUCTURE','OTHER')),
    CONSTRAINT chk_incidents_severity CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT chk_incidents_urgency CHECK (urgency BETWEEN 1 AND 5),
    CONSTRAINT chk_incidents_status CHECK (status IN
        ('REPORTED','ACKNOWLEDGED','DISPATCHED','IN_PROGRESS','RESOLVED','CLOSED','CANCELLED')),
    CONSTRAINT fk_incidents_zone FOREIGN KEY (zone_id) REFERENCES city_zones (id) ON DELETE RESTRICT,
    CONSTRAINT fk_incidents_road FOREIGN KEY (road_id) REFERENCES roads (id) ON DELETE SET NULL,
    CONSTRAINT fk_incidents_reporter FOREIGN KEY (reported_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE incident_history (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    incident_id  BIGINT        NOT NULL,
    actor_id     BIGINT        NULL,
    action       VARCHAR(30)   NOT NULL,
    from_value   VARCHAR(160)  NULL,
    to_value     VARCHAR(160)  NULL,
    note         VARCHAR(500)  NULL,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_ihist_incident FOREIGN KEY (incident_id) REFERENCES incidents (id) ON DELETE CASCADE,
    CONSTRAINT fk_ihist_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Resources and assignments
-- ---------------------------------------------------------------------
CREATE TABLE resources (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    code                 VARCHAR(16)   NOT NULL,
    name                 VARCHAR(120)  NOT NULL,
    resource_type        VARCHAR(20)   NOT NULL,
    status               VARCHAR(12)   NOT NULL DEFAULT 'AVAILABLE',
    home_zone_id         BIGINT        NOT NULL,
    crew_size            TINYINT UNSIGNED NOT NULL DEFAULT 2,
    last_maintenance_at  TIMESTAMP     NULL,
    notes                VARCHAR(255)  NULL,
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_resources_code UNIQUE (code),
    CONSTRAINT chk_resources_type CHECK (resource_type IN
        ('AMBULANCE','FIRE_ENGINE','POLICE_UNIT','UTILITY_TEAM','EMERGENCY_SUPPORT')),
    CONSTRAINT chk_resources_status CHECK (status IN ('AVAILABLE','ASSIGNED','MAINTENANCE','OFFLINE')),
    CONSTRAINT chk_resources_crew CHECK (crew_size BETWEEN 1 AND 20),
    CONSTRAINT fk_resources_zone FOREIGN KEY (home_zone_id) REFERENCES city_zones (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- active_resource_id is non-NULL only while an assignment is open. The UNIQUE
-- constraint on it makes a double assignment impossible at the database level,
-- in addition to the service-level check performed inside a transaction.
CREATE TABLE resource_assignments (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    resource_id         BIGINT        NOT NULL,
    incident_id         BIGINT        NOT NULL,
    assigned_by         BIGINT        NULL,
    assigned_at         TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at         TIMESTAMP     NULL,
    released_by         BIGINT        NULL,
    release_note        VARCHAR(255)  NULL,
    active_resource_id  BIGINT GENERATED ALWAYS AS (IF(released_at IS NULL, resource_id, NULL)) STORED,
    PRIMARY KEY (id),
    CONSTRAINT uq_assign_active_resource UNIQUE (active_resource_id),
    CONSTRAINT fk_assign_resource FOREIGN KEY (resource_id) REFERENCES resources (id) ON DELETE RESTRICT,
    CONSTRAINT fk_assign_incident FOREIGN KEY (incident_id) REFERENCES incidents (id) ON DELETE CASCADE,
    CONSTRAINT fk_assign_by FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_assign_released_by FOREIGN KEY (released_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Citizen complaints
-- ---------------------------------------------------------------------
CREATE TABLE complaints (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    reference_code      VARCHAR(48)   NOT NULL,
    resident_id         BIGINT        NOT NULL,
    category            VARCHAR(20)   NOT NULL,
    title               VARCHAR(160)  NOT NULL,
    description         TEXT          NOT NULL,
    zone_id             BIGINT        NOT NULL,
    location_note       VARCHAR(255)  NULL,
    priority            VARCHAR(10)   NOT NULL DEFAULT 'MEDIUM',
    status              VARCHAR(16)   NOT NULL DEFAULT 'SUBMITTED',
    resolution_note     VARCHAR(1000) NULL,
    linked_incident_id  BIGINT        NULL,
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at         TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_complaints_ref UNIQUE (reference_code),
    CONSTRAINT chk_complaints_category CHECK (category IN
        ('ROADS','WATER','ELECTRICITY','SANITATION','NOISE','STREETLIGHT','PUBLIC_SAFETY','OTHER')),
    CONSTRAINT chk_complaints_priority CHECK (priority IN ('LOW','MEDIUM','HIGH')),
    CONSTRAINT chk_complaints_status CHECK (status IN
        ('SUBMITTED','UNDER_REVIEW','IN_PROGRESS','RESOLVED','REJECTED')),
    CONSTRAINT fk_complaints_resident FOREIGN KEY (resident_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_complaints_zone FOREIGN KEY (zone_id) REFERENCES city_zones (id) ON DELETE RESTRICT,
    CONSTRAINT fk_complaints_incident FOREIGN KEY (linked_incident_id) REFERENCES incidents (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE complaint_history (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id  BIGINT        NOT NULL,
    actor_id      BIGINT        NULL,
    actor_role    VARCHAR(16)   NULL,
    from_status   VARCHAR(16)   NULL,
    to_status     VARCHAR(16)   NOT NULL,
    note          VARCHAR(1000) NULL,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_chist_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_chist_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Alerts (PUBLIC alerts are visible to residents; STAFF alerts are not)
-- ---------------------------------------------------------------------
CREATE TABLE alerts (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    title        VARCHAR(160)  NOT NULL,
    message      VARCHAR(600)  NOT NULL,
    severity     VARCHAR(10)   NOT NULL,
    audience     VARCHAR(10)   NOT NULL,
    zone_id      BIGINT        NULL,
    source_type  VARCHAR(12)   NOT NULL DEFAULT 'MANUAL',
    source_id    BIGINT        NULL,
    active       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_by   BIGINT        NULL,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at   TIMESTAMP     NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_alerts_severity CHECK (severity IN ('INFO','WARNING','CRITICAL')),
    CONSTRAINT chk_alerts_audience CHECK (audience IN ('PUBLIC','STAFF')),
    CONSTRAINT chk_alerts_source CHECK (source_type IN ('INCIDENT','TRAFFIC','RESOURCE','SYSTEM','MANUAL')),
    CONSTRAINT fk_alerts_zone FOREIGN KEY (zone_id) REFERENCES city_zones (id) ON DELETE SET NULL,
    CONSTRAINT fk_alerts_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE alert_reads (
    alert_id  BIGINT     NOT NULL,
    user_id   BIGINT     NOT NULL,
    read_at   TIMESTAMP  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (alert_id, user_id),
    CONSTRAINT fk_areads_alert FOREIGN KEY (alert_id) REFERENCES alerts (id) ON DELETE CASCADE,
    CONSTRAINT fk_areads_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Activity / audit log
-- ---------------------------------------------------------------------
CREATE TABLE activity_logs (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    actor_id     BIGINT        NULL,
    actor_role   VARCHAR(16)   NULL,
    action       VARCHAR(40)   NOT NULL,
    entity_type  VARCHAR(30)   NOT NULL,
    entity_id    BIGINT        NULL,
    details      VARCHAR(500)  NULL,
    ip_address   VARCHAR(45)   NULL,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_activity_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Scenario simulations (hypothetical — never mutate operational tables)
-- ---------------------------------------------------------------------
CREATE TABLE scenario_definitions (
    code                VARCHAR(30)   NOT NULL,
    name                VARCHAR(100)  NOT NULL,
    description         VARCHAR(500)  NOT NULL,
    target_kind         VARCHAR(10)   NOT NULL,
    default_parameters  JSON          NOT NULL,
    enabled             BOOLEAN       NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code),
    CONSTRAINT chk_scenario_target CHECK (target_kind IN ('ZONE','ROAD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE scenario_runs (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    scenario_code    VARCHAR(30)   NOT NULL,
    run_mode         VARCHAR(12)   NOT NULL DEFAULT 'SINGLE',
    run_by           BIGINT        NULL,
    parameters_json  JSON          NOT NULL,
    result_json      JSON          NOT NULL,
    impact_score     DECIMAL(5,1)  NOT NULL,
    risk_level       VARCHAR(10)   NOT NULL,
    summary          VARCHAR(500)  NOT NULL,
    duration_ms      INT UNSIGNED  NOT NULL DEFAULT 0,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_runs_mode CHECK (run_mode IN ('SINGLE','SWEEP')),
    CONSTRAINT chk_runs_risk CHECK (risk_level IN ('LOW','MODERATE','HIGH','SEVERE')),
    CONSTRAINT chk_runs_score CHECK (impact_score BETWEEN 0 AND 100),
    CONSTRAINT fk_runs_scenario FOREIGN KEY (scenario_code) REFERENCES scenario_definitions (code) ON DELETE RESTRICT,
    CONSTRAINT fk_runs_user FOREIGN KEY (run_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Administrative settings (read by the services; editable by ADMIN)
-- ---------------------------------------------------------------------
CREATE TABLE app_settings (
    setting_key    VARCHAR(60)   NOT NULL,
    setting_value  VARCHAR(255)  NOT NULL,
    value_type     VARCHAR(10)   NOT NULL,
    label          VARCHAR(120)  NOT NULL,
    description    VARCHAR(255)  NOT NULL,
    updated_by     BIGINT        NULL,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (setting_key),
    CONSTRAINT chk_settings_type CHECK (value_type IN ('STRING','INT','DECIMAL')),
    CONSTRAINT fk_settings_user FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
