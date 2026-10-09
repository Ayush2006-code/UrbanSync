# Testing

## Commands (Windows Command Prompt)

```bat
:: Unit tests (no database needed) — part of every build
mvn clean test

:: Build the WAR (runs the unit tests first; a failing test stops the build)
mvn clean package

:: MySQL integration tests (needs a dedicated test database, see below)
mvn clean verify -Pintegration
```

Surefire reports: `target\surefire-reports\`. Failsafe (integration) reports: `target\failsafe-reports\`.

## Unit tests (`src/test/java`, classes ending in `Test`)

| Area | Test class | What is proven |
|---|---|---|
| Password hashing | `security/PasswordHasherTest` | BCrypt format, verification, salting, malformed hashes rejected, 72-byte limit, the demo hash in `04_demo_users.sql` matches the documented password |
| Role rules | `security/AccessPolicyTest`, `security/PageAccessRulesTest` | Resident/planner/admin permission matrix, 401 vs 403, page access per role |
| Brute-force protection | `security/LoginAttemptTrackerTest` | Lockout, expiry, reset, concurrent updates from 8 threads |
| Tokens | `security/SecurityTokensTest` | Randomness/format, SHA-256 vector, constant-time compare |
| Incident priority | `service/IncidentTriageTest` | Every PriorityQueue rule, deterministic tie-break on shuffled input, dispatch filter, reasons |
| Incident validation | `service/IncidentRulesTest` | Field errors, wrong types, trimming |
| Resource assignment rules | `service/AssignmentRulesTest` | Double assignment, unavailable units, closed incidents, status rules |
| Complaint ownership | `service/ComplaintAccessTest` | Resident filter forced to own id, view rules |
| CSV export authorisation | `service/ReportAuthorizationTest` | Residents only export complaints; staff permissions; unknown reports |
| Settings validation | `service/SettingsValidationTest` | Ranges, integers, lengths |
| Transactions | `dao/TransactionManagerTest` | Commit, rollback on application and SQL errors, constraint → 409, failed rollback, auto-commit restore, connection close |
| SQL binding | `dao/JdbcTest` | Typed `PreparedStatement` setters (injection text bound as data), LIKE escaping |
| JSON | `util/JsonTest` | Escaping, records, password never serialised, round trip, malformed input → 400 |
| Input | `util/InputTest`, `util/CsvWriterTest` | Typed reading, all errors collected, formula-injection protection |
| Analytics | `analytics/CityHealthCalculatorTest`, `analytics/ReadinessCalculatorTest` | Documented formulas, clamping, grades, divide-by-zero safety |
| Domain rules | `model/StatusRulesTest` | Traffic thresholds, restricted capacity, incident and complaint transitions |
| Simulations | `simulation/ScenarioSimulatorsTest` | All 6 scenarios, determinism, specific calculations (diverted volume, fire deficits, backup facilities, water balance), parameter validation |
| Non-mutation | `simulation/SnapshotImmutabilityTest` | Running every scenario on every target leaves the snapshot unchanged; collections are unmodifiable |
| Concurrency | `simulation/SweepRunnerTest` | Concurrent = sequential results, pool threads used, failure isolation, rejection → busy, clean shutdown |
| Filters (integration) | `filter/SecurityFiltersTest` | 401/redirect/403 by role, CSRF rejected/accepted, security headers |
| Servlets (integration) | `servlet/ApiServletIntegrationTest`, `servlet/RouteTest` | Real servlets with in-memory request/response: role denials happen before any database access, 404/400 JSON errors, health, CSRF endpoint |
| Configuration | `config/AppConfigTest` | Missing variables named, production defaults, overrides, masking |

Servlet and filter tests use small dynamic-proxy fakes (`testsupport/FakeHttp`, `testsupport/FakeJdbc`), so they need neither Tomcat nor MySQL.

## MySQL integration tests (`*IT`, profile `integration`)

| Class | What is proven against real MySQL |
|---|---|
| `IncidentWorkflowIT` | Create → assign (resource ASSIGNED, incident DISPATCHED) → double assign rejected → resolve releases resources; invalid transitions; planner denials; queue head from seed data |
| `TransactionRollbackIT` | Partial work rolled back; UNIQUE open-assignment key; CHECK and FK constraints |
| `ComplaintOwnershipIT` | Resident list/detail/export restricted to own complaints; anonymised staff names; new complaint visibility |
| `SimulationNoMutationIT` | `CHECKSUM TABLE` of 10 operational tables identical before/after runs and a sweep; history stored and readable |
| `AuthAndDashboardIT` | Demo logins, production block, reset link single use, dashboard KPIs equal the seed data, twin/public queries |

These tests also execute the real SQL scripts in `database/` (reset → schema → indexes → seed → demo users) before each class.

### Setting up the test database

```bat
mysql -u root -p -e "CREATE DATABASE urbansync_test CHARACTER SET utf8mb4"
set "URBANSYNC_TEST_DB_URL=jdbc:mysql://localhost:3306/urbansync_test"
set "URBANSYNC_TEST_DB_USER=root"
set "URBANSYNC_TEST_DB_PASSWORD=your-root-password"
mvn clean verify -Pintegration
```

The `set` commands apply only to that Command Prompt window; run Maven in the same window. The database name **must start with `urbansync`** (the reset script refuses otherwise) and must not be your real application database. If the variables are missing, the integration tests **fail** with an explanation — they are never silently skipped.

## Manual verification checklist

After deployment, sign in as each demo user and check:

1. Admin: dashboard loads; open an incident → assign a suggested resource → status becomes Dispatched; release it.
2. Admin: try to assign the same resource twice from two browser tabs → the second gets "already assigned".
3. Planner: Traffic → update a road to CLOSED with a reason → a public alert appears; reopen → alert deactivates.
4. Planner: Simulations → run Road closure on Meridian Avenue; run a Heavy rain sweep; open the run from history.
5. Resident: Report a problem; open it; confirm another resident's complaint id gives "not found" (`/api/complaints/6` while signed in as `resident@`).
6. Resident: open `/urbansync/app/dashboard.html` directly → 403 page.
7. Sign out → the browser back button does not show protected pages.

## How the sandbox build was verified

See the final delivery notes: the unit tests were compiled and executed in the development sandbox with a JUnit-compatible runner because Maven Central was not reachable there; `mvn test`/`mvn package` themselves must be run on your machine.
