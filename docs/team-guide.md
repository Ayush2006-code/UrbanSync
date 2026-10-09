# Team guide

This guide lets several people work on UrbanSync in parallel without conflicting changes. Fill in the ownership table with your real team; it is intentionally left blank.

## Suggested module ownership

Modules are vertical slices: each one has its own DAO, service, servlet and page script, so owners rarely edit the same files.

| Module | Backend files | Frontend files | Owner |
|---|---|---|---|
| Authentication, users, profile, settings | `AuthService`, `UserService`, `SettingsService`, `AuthServlet`, `ProfileServlet`, `AdminServlet`, `security/*` | `login.js`, `password-reset.js`, `profile.js`, `users.js`, `settings.js` | |
| Incidents and prioritisation | `IncidentDao`, `IncidentService`, `IncidentTriage`, `IncidentRules`, `IncidentServlet` | `incidents.js` | |
| Resources | `ResourceDao`, `ResourceService`, `AssignmentRules`, `ReadinessCalculator`, `ResourceServlet` | `resources.js` | |
| Traffic | `RoadDao`, `TrafficService`, `TrafficServlet`, `TrafficLevel` | `traffic.js` | |
| Complaints and residents | `ComplaintDao`, `ComplaintService`, `ComplaintServlet` | `complaints.js`, `resident-*.js` | |
| Dashboard, twin, alerts, activity, reports | `DashboardService`, `DigitalTwinService`, `AlertService`, `ActivityService`, `ReportService`, related servlets | `dashboard.js`, `twin.js`, `alerts.js`, `activity.js`, `reports.js` | |
| Simulation engine | `simulation/*`, `SimulationService`, `SimulationServlet` | `simulations.js` | |
| Database and documentation | `database/*`, `docs/*` | | |

Shared files (`core.js`, `shell.js`, `app.css`, `ApiServlet`, `AccessPolicy`, `AppContext`, `01_schema.sql`) should be changed through small, reviewed pull requests so that everyone sees the change.

## How to add a feature (checklist)

1. **Schema**: add columns/tables in `01_schema.sql` (and seed rows in `03_seed_data.sql`); update `05_verification.sql`.
2. **Model/DAO**: map the new fields; use `Jdbc` helpers and parameters only.
3. **Permission**: add a `Permission` and grant it in `AccessPolicy` (the class refuses to load if a permission has no rule).
4. **Service**: `AccessPolicy.require(...)`, validate with `Input`, write inside `tx.inTransaction`, record `activity.record(...)`.
5. **Servlet**: add the route in the module's servlet; keep it to "parse → call service → write JSON".
6. **Wire**: construct new services in `AppContext`.
7. **Frontend**: use `US.get/post`, `US.field`, `US.submit`, `US.table`; no inline scripts (CSP).
8. **Tests**: a unit test for rules; extend an `*IT` test if SQL changed.

## Git workflow

- `main` is always buildable. Work on branches named `feature/<module>-<topic>` or `fix/<topic>`.
- Open a pull request; the GitHub Actions workflow (`.github/workflows/build.yml`) compiles, runs all unit tests and packages the WAR.
- At least one teammate reviews each pull request. Do not merge with failing checks.
- Commit messages: imperative and specific ("Add priority change to incident detail").
- Never commit `setenv.bat`, `.env` or any real password (`.gitignore` already excludes them).

## Recording contributions

For the teamwork review, keep evidence that comes from your real history: pull requests, review comments, issue assignments and `git shortlog -sn`. Do not create placeholder commits or invented attributions.
