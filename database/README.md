# UrbanSync database

MySQL 8.0.16 or newer (CHECK constraints are enforced from 8.0.16). All scripts are plain SQL.

| File | Step | What it does |
|---|---|---|
| `00_create_database.sql` | 0 (once, as root) | Creates the `urbansync` database and a least-privilege `urbansync_app` user |
| `01_schema.sql` | 1 | Creates the 17 tables with keys, foreign keys and CHECK constraints |
| `02_indexes.sql` | 2 | Secondary indexes used by filters, sorting and dashboards |
| `03_seed_data.sql` | 3 | Demo city "Nova Meridian": 9 zones, 16 roads, 448 traffic readings, 25 resources, 22 incidents, alerts, scenario definitions, settings. No accounts. |
| `04_demo_users.sql` | 4 (demo only) | 4 demo accounts, 12 complaints, activity, 5 stored simulation runs |
| `05_verification.sql` | 5 | Read-only checks; every row should say `PASS` |
| `06_reset_demo_data.sql` | optional | Drops ONLY the 17 UrbanSync tables (refuses to run unless the database name starts with `urbansync`) |
| `init_all.sql` | 1â€“5 | Runs steps 1â€“5 in order with one password prompt |
| `init_production.sql` | 1â€“3 | Same without the demo accounts |

Timestamps in the seed data are relative to `NOW()`, so the dashboard trends look current whenever you load them.

## One-time setup (Windows, Command Prompt)

Use **Command Prompt** (`cmd.exe`), not PowerShell: PowerShell does not support the `<` redirection used below.
If `mysql` is not recognised, use its full path, usually
`"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"`.

1. Open `database\00_create_database.sql` in a text editor and replace `CHANGE_ME_local_password` with a password of your own.
2. From the project root folder (the folder that contains `pom.xml`):

```bat
cd C:\path\to\UrbanSync
mysql -u root -p < database\00_create_database.sql
mysql -u root -p urbansync < database\init_all.sql
```

The second command prints the verification table at the end â€” every check should be `PASS`.

`init_all.sql` uses `SOURCE database/01_schema.sql` etc., which is why it must be run from the project root.

**MySQL Workbench alternative:** open each file 01 â†’ 05 in order, select the `urbansync` schema (double-click it), and execute (lightning icon).

### WARNING: DESTRUCTIVE DATABASE OPERATION

This script permanently drops 17 UrbanSync tables. Never run it on a production database. Take a verified backup and confirm the selected database before execution.

## Rebuilding the demo data

```bat
mysql -u root -p urbansync < database\06_reset_demo_data.sql
mysql -u root -p urbansync < database\init_all.sql
```

## Demo accounts

Created by `04_demo_users.sql`. All use the password **`UrbanSync#Demo2026`** (stored only as a BCrypt hash).

| Email | Role | Notes |
|---|---|---|
| `admin@urbansync.local` | ADMIN | Everything, including users, settings, resource assignment |
| `planner@urbansync.local` | PLANNER | Operations, traffic updates, simulations; no assignment or user admin |
| `resident@urbansync.local` | RESIDENT | Rohan Verma, Riverside â€” owns complaints CMP-00001â€“00005 and 00011 |
| `resident2@urbansync.local` | RESIDENT | Ananya Iyer, Hillcrest â€” owns the other complaints (use to test isolation) |

These are flagged `demo_account = TRUE`. With `URBANSYNC_ENV=production` the application **refuses to sign them in**, so a well-known password can never open a production system. Do not load `04_demo_users.sql` into a production database.

## Creating real accounts (production)

1. Build the project once (`mvn clean package`), then generate a BCrypt hash â€” the password is typed without being shown and never stored:

```bat
java -cp "target\urbansync\WEB-INF\classes;target\urbansync\WEB-INF\lib\*" com.urbansync.tools.HashPasswordTool
```

(macOS/Linux: replace `;` with `:` and `\` with `/`.)

2. Insert the first administrator with that hash:

```sql
INSERT INTO users (email, password_hash, full_name, role, active, demo_account)
VALUES ('you@yourcity.org', '<paste the $2y$12$... hash>', 'Your Name', 'ADMIN', TRUE, FALSE);
```

3. Sign in and create every other account from **Administration â†’ Users**.

## Password resets

There is no e-mail service in this project. A reset request creates a single-use token (only its SHA-256 hash is stored, valid 30 minutes). The link is:

- written to the Tomcat log (`catalina.out` / `catalina.<date>.log`) when `URBANSYNC_ENV=development`, or
- issued by an administrator from **Users â†’ (user) â†’ Create reset link**, in any environment.

## Schema overview

```
city_zones â”€â”¬â”€< roads (from_zone_id, to_zone_id) â”€< traffic_readings
            â”œâ”€< incidents â”€< incident_history
            â”‚       â””â”€< resource_assignments >â”€ resources (home_zone_id)
            â”œâ”€< complaints (linked_incident_id â†’ incidents) â”€< complaint_history
            â”œâ”€< alerts â”€< alert_reads >â”€ users
            â””â”€< users (home_zone_id)
users â”€< activity_logs, password_reset_tokens, scenario_runs >â”€ scenario_definitions
app_settings (key/value, updated_by â†’ users)
```

Integrity rules enforced by the database itself:

- `resource_assignments.active_resource_id` is a generated column that is non-NULL only while an assignment is open; a UNIQUE key on it makes double assignment impossible even under concurrent requests.
- CHECK constraints restrict every status/enum column, urgency (1â€“5), indexes (0â€“100), lanes, capacity and speeds.
- Foreign keys use `RESTRICT` for master data (zones, resources, residents), `CASCADE` for history rows, and `SET NULL` for optional actor references so audit history survives user changes.

