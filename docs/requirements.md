# Requirements

## Problem

City operations are run from disconnected tools: incidents in one system, traffic in another, response units on whiteboards, citizen complaints in an inbox. Decision makers cannot see the combined state of the city, cannot tell which incident to handle next on a consistent basis, and cannot test the consequences of a decision ("what if we close Meridian Avenue for six hours?") before acting.

UrbanSync gives administrators and planners one operational picture of the city (a schematic **digital twin**), consistent prioritisation and resource assignment, a channel for residents to report problems, and **deterministic what-if simulations** that estimate the impact of a scenario from the current recorded state without changing it.

## Users

| Role | Goal |
|---|---|
| ADMIN | Run city operations end to end: incidents, resource dispatch, traffic, complaints, alerts, users, settings, audit |
| PLANNER | Monitor the city, update traffic and incidents, review complaints, run simulations to plan interventions |
| RESIDENT | Report problems, follow their own complaints, see public alerts and road disruptions |

## Functional requirements

| ID | Requirement | Where implemented |
|---|---|---|
| F1 | Sign in with email and password; sign out; sessions expire after 30 minutes idle | `AuthServlet`, `AuthService`, web.xml |
| F2 | Forgot / reset password with single-use expiring links | `AuthService.requestPasswordReset/resetPassword`, `forgot-password.html`, `reset-password.html` |
| F3 | Role-based navigation and server-side authorisation for every endpoint and page | `AccessPolicy`, `PageAccessRules`, `AuthFilter`, services |
| F4 | City overview: health score with explained components, KPIs, zone status, trends, alerts, dispatch queue, readiness, recent activity and simulations | `DashboardService`, `dashboard.js` |
| F5 | Incident CRUD, filters, search, sort, pagination, status workflow, priority changes, history | `IncidentService`, `IncidentDao`, `incidents.js` |
| F6 | PriorityQueue-based dispatch order with deterministic tie-breaking | `IncidentTriage` |
| F7 | Resource registry, availability, maintenance, transactional assign/release, no double assignment, readiness and utilisation | `ResourceService`, `AssignmentRules`, `ReadinessCalculator`, DB unique key |
| F8 | Roads, traffic readings, one shared traffic-level definition, alerts on congestion/closure, trends | `TrafficService`, `TrafficLevel`, `RoadDao` |
| F9 | Complaints: submission by residents, staff review workflow, priority, escalation to an incident, residents see only their own | `ComplaintService`, `ComplaintDao` |
| F10 | Digital twin: zones, roads, incidents, resources, alerts on a labelled illustrative schematic, filters, zone details; read-only | `DigitalTwinService`, `twin.js` |
| F11 | Six scenarios (road closure, heavy rain, major fire, power failure, water shortage, major accident) with parameters, before/after metrics, affected zones, resource needs, recommendations, assumptions; stored history | `simulation` package, `SimulationService` |
| F12 | Vulnerability sweep: one scenario for every zone/road computed in parallel and ranked | `SweepRunner`, bounded `ExecutorService` |
| F13 | Alerts with severity, audience, read/unread; activity log with actor, action, entity, details | `AlertService`, `ActivityService` |
| F14 | CSV exports that respect permissions and filters | `ReportService`, `ReportServlet` |
| F15 | Profile, theme and display preferences, password change; admin user management and settings | `UserService`, `SettingsService`, `profile.js`, `users.js`, `settings.js` |

## Non-functional requirements

| ID | Requirement | How it is met |
|---|---|---|
| N1 Security | BCrypt password hashes; session fixation protection; CSRF tokens on every state-changing request; HttpOnly + SameSite cookies (Secure in production); CSP and security headers; parameterised SQL only; ownership checks; no stack traces to users; login throttling | see `docs/architecture.md` → Security |
| N2 Integrity | Transactions around related changes; FK, UNIQUE and CHECK constraints; row locks before assignment | `TransactionManager`, `01_schema.sql` |
| N3 Reliability | Clear startup diagnostics when configuration or database is missing; automatic retry; graceful shutdown of pools | `AppBootstrap`, `StartupGuardFilter`, `AppLifecycleListener` |
| N4 Performance | HikariCP pool; indexed queries; bounded simulation pool; paginated lists | `DataSourceFactory`, `02_indexes.sql` |
| N5 Usability & accessibility | Responsive layout to 360 px; keyboard navigation and visible focus; labelled fields; native `<dialog>` modals; live regions for toasts; reduced-motion support; dark mode | `app.css`, `core.js` |
| N6 Honesty of data | All metrics computed from database records; simulations labelled as rule-based estimates; twin geometry labelled illustrative | services, UI copy |
| N7 Portability | One WAR, context-path independent URLs, configuration through environment variables or a properties file | `core.js` (`US.base`), `AppConfig` |
| N8 Maintainability | Layered packages, constructor injection, single permission matrix, shared JSON/validation utilities, automated tests | `docs/architecture.md`, `docs/testing.md` |

## Out of scope (documented limitations)

- E-mail/SMS delivery (reset links are logged in development or issued by an administrator).
- Real geographic maps (the digital twin is a schematic).
- Real-time sensor ingestion (traffic readings are entered by staff or seeded).
- Predictive accuracy: simulations are explainable rule-based estimates, not forecasts.
