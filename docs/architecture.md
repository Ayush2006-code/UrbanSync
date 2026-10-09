# Architecture

UrbanSync is **one Maven project → one WAR → one Tomcat context**. Every module shares the same authentication, permission matrix, connection pool, transaction manager, JSON layer and design system.

```
Browser (HTML + CSS + JS, no build step)
  │  fetch() JSON, X-CSRF-Token header, session cookie
  ▼
Tomcat 10.1 ── web.xml filters (in order)
  1 SecurityHeadersFilter  CSP, nosniff, frame-deny; per-request audit context (client IP)
  2 StartupGuardFilter     503 diagnostics until configuration + database are OK (auto retry)
  3 AuthFilter             /api/* → 401 JSON without session; /app/* → login redirect or 403 by role
  4 CsrfFilter             POST/PUT/DELETE on /api/* need the session's CSRF token
  ▼
Servlets (servlet package, @WebServlet) — parse input, call ONE service method, write JSON
  ▼
Services (service package) — permissions, validation, business rules, transactions, audit
  │        ├─ analytics: CityHealthCalculator, ReadinessCalculator, ZoneGeometry (pure)
  │        └─ simulation: CitySnapshot, 6 ScenarioSimulators, SweepRunner (+ bounded ExecutorService)
  ▼
DAOs (dao package) — SQL with PreparedStatement only; take a Connection from the TransactionManager
  ▼
HikariCP pool → MySQL 8 (FK, UNIQUE, CHECK constraints)
```

## Packages

| Package | Responsibility | Key classes |
|---|---|---|
| `config` | Configuration, connection pool, wiring, lifecycle | `AppConfig`, `DataSourceFactory`, `AppContext` (composition root), `AppBootstrap`, `AppLifecycleListener` |
| `model` | Entities, enums, immutable records | `BaseEntity` ← `User`, `Zone`, `Road`, `Incident`, `Resource`, `Complaint`, `Alert`; `Records.*`; enums with behaviour (`IncidentStatus.allowedNext`, `TrafficLevel.classify`) |
| `dto` | Request/response shapes | `Filters.*` (validated filters), `PageRequest`, `PageResult<T>` |
| `dao` | JDBC persistence | `Jdbc` (generic helpers), `TransactionManager`, one DAO per aggregate |
| `service` | Business logic | `IncidentService`, `IncidentTriage` (PriorityQueue), `ResourceService`, `AssignmentRules`, `TrafficService`, `ComplaintService`, `DashboardService`, `DigitalTwinService`, `SimulationService`, `ReportService`, `AuthService`, `UserService`, `AlertService`, `ActivityService`, `SettingsService`, `ReferenceService` |
| `analytics` | Pure calculations | `CityHealthCalculator`, `ReadinessCalculator`, `ZoneGeometry` |
| `simulation` | What-if engine | `ScenarioSimulator` ← `AbstractScenarioSimulator` ← 6 simulators; `CitySnapshot`, `TrafficModel`, `ScenarioParameters`, `SimulationResult`, `SweepRunner`, `SimulationExecutors`, `DemoCity`, `ConcurrencyDemo` |
| `security` | Security primitives | `PasswordHasher` (BCrypt), `PasswordPolicy`, `AccessPolicy` + `Permission`, `PageAccessRules`, `SessionUser`, `SecurityTokens`, `LoginAttemptTracker`, `RequestContext` |
| `filter` | Request pipeline | see above |
| `servlet` | HTTP API | `ApiServlet` (base), `Route`, one servlet per module, `ErrorPageServlet`, `HealthServlet` |
| `exception` | Error hierarchy | `UrbanSyncException` (abstract: status + code) ← Validation, NotFound, AccessDenied, Authentication, Conflict, DataAccess, Configuration, RateLimited, ServiceBusy |
| `util` | Shared helpers | `Json`/`JsonParser`, `Input` + `Validator`, `CsvWriter`, `Strings` |
| `tools` | CLI | `HashPasswordTool` |

## Request flow example: assigning a resource

1. `resources.js` → `POST /api/resources/9/assign {"incidentId":7}` with `X-CSRF-Token`.
2. Filters: headers → startup guard → `AuthFilter` (session present) → `CsrfFilter` (token matches).
3. `ResourceServlet.doPost` matches `/{id}/assign`, calls `ResourceService.assign(user, 9, body)`.
4. `AccessPolicy.require(user, RESOURCE_ASSIGN)` (ADMIN only) → validation of `incidentId`.
5. `TransactionManager.inTransaction`: lock incident row, lock resource row (`SELECT … FOR UPDATE`, always in this order), apply `AssignmentRules`, insert assignment, mark resource ASSIGNED, move incident to DISPATCHED if it was waiting, write incident history and audit entry → **commit**. Any exception → **rollback** of all of it.
6. The UNIQUE key on `active_resource_id` is the last line of defence against a concurrent double assignment (→ 409 Conflict).
7. `ApiServlet` serialises the result; errors become `{error:{code,message,fields}}` with the right HTTP status.

## Security design

| Threat | Control |
|---|---|
| Password theft | BCrypt cost 12 (Bouncy Castle `OpenBSDBCrypt`), 72-byte limit enforced, strength policy; dummy hash check for unknown emails (no timing enumeration) |
| Brute force | `LoginAttemptTracker`: 5 failures / 15 min → 15 min lockout (thread-safe) |
| Session fixation / theft | `changeSessionId()` after login; `invalidate()` on logout; HttpOnly, SameSite=Lax, Secure in production; 30-min idle timeout; cookie-only tracking |
| CSRF | Synchroniser token in the session, required in `X-CSRF-Token` for every state-changing API call including login; constant-time comparison |
| XSS | All dynamic HTML escaped by `US.html` tagged templates; JSON escapes `<`, `>`, `&`; CSP `script-src 'self'` (no inline scripts) |
| SQL injection | Only `PreparedStatement` parameters; sort keys and filters mapped through whitelists; LIKE wildcards escaped |
| Broken access control | One permission matrix (`AccessPolicy`) checked in every service method; page rules in `AuthFilter`; residents' complaint queries are forced to `resident_id = session user` and other residents' records answer 404 |
| CSV injection | `CsvWriter` prefixes `= + - @` cells |
| Information leakage | Generic messages for 500/SQL errors with a reference id; stack traces only in server log; password hash never serialised (explicit `toJson`) |
| Open redirect | Login `next` parameter must match `/app/…html` |
| Misconfiguration | Startup diagnostics name missing variables (never their values); demo accounts blocked in production |

## Concurrency design

- **Request threads** (Tomcat) run services concurrently. Services are stateless; shared mutable state is limited to thread-safe structures (`ConcurrentHashMap` in `LoginAttemptTracker`, `ThreadLocal` in `RequestContext` which is always cleared).
- **Simulation pool**: one bounded `ThreadPoolExecutor` per application (N threads, queue 64, AbortPolicy → HTTP 503 "busy"), created by `AppContext`, shut down in `AppLifecycleListener.contextDestroyed` (`shutdown` → `awaitTermination` → `shutdownNow`).
- **Sweeps** submit one `Callable` per zone/road via `invokeAll` with a timeout. Tasks read the same immutable `CitySnapshot` and build private `TrafficModel` copies, so they share nothing mutable and never touch the database. Failures and timeouts are isolated per target.

## Frontend architecture

- Static HTML pages (`/app/*.html`) contain only `<main id="content">`. `shell.js` loads `/api/auth/me`, builds the role-based sidebar and top bar, then runs the page module registered with `US.page()`.
- `core.js`: context-path detection (`US.base`), fetch wrapper with CSRF and error mapping, escaping templates, badges, toasts, `<dialog>` modals, form helpers (server field errors shown inline), tables, pagination, CSV download.
- `charts.js`: dependency-free SVG line/bar/gauge charts that read colours from CSS variables (theme aware).
- Forms for scenarios are generated from the server's `ParameterSpec`s; enum options come from `/api/reference`, so the UI cannot drift from the server.

## Data model

17 tables; see `database/README.md` for the diagram and constraint strategy.

## Key design decisions

| Decision | Reason |
|---|---|
| Servlets + static pages, no SPA framework | Meets the course stack, no Node build, easy to deploy as one WAR |
| Own JSON writer/parser | Explicit serialisation prevents leaking fields; zero dependencies; fully unit-tested |
| DAOs take a `Connection` | Services decide transaction boundaries; DAOs stay simple and composable |
| Rule-based simulations | Explainable and deterministic; every number has a documented formula |
| Schematic twin | Honest about geometry; no paid map API needed |
