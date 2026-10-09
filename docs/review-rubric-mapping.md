# Review rubric mapping

Each criterion is mapped to the code, documents and tests that demonstrate it.

## Review 1 (33 marks)

### A. Problem understanding & solution design (8)

| Expectation | Evidence |
|---|---|
| Real-world problem | `docs/requirements.md` → Problem |
| Functional / non-functional requirements | `docs/requirements.md` (F1–F15, N1–N8) |
| Coherent architecture, layer separation | `docs/architecture.md`; packages `servlet` → `service` → `dao`, plus `model`, `dto`, `analytics`, `simulation`, `security`, `filter`, `config` |
| Meaningful module relationships | Complaint escalation creates incidents; assignments change incident and resource state together; traffic updates raise alerts; dashboard, twin and simulations read the same operational data; every module writes the shared activity log |
| Documented solution | `README.md`, `docs/*` |

### B. Core Java concepts (10)

Full map with file paths: `docs/java-concepts.md`.

| Concept | Primary evidence |
|---|---|
| Encapsulation, inheritance, polymorphism, abstraction, interfaces, constructors, access modifiers | `BaseEntity` hierarchy; `ScenarioSimulator` → `AbstractScenarioSimulator` → 6 simulators; `UrbanSyncException` hierarchy; `JsonSerializable` |
| Collections (List, Map, Set, Queue) | `EnumMap` permission matrix, `EnumSet` transitions, `ConcurrentHashMap`, `ArrayBlockingQueue`, streams with grouping/sorting |
| PriorityQueue incident management | `service/IncidentTriage.java` (+ `IncidentTriageTest`), used by Incidents → Dispatch queue and the dashboard |
| Exception handling | `exception/*`, `TransactionManager`, `ApiServlet.service`, `Input`/`Validator` |
| Multithreading | `SweepRunner` + bounded `ExecutorService` (`SimulationExecutors`), `ConcurrencyDemo`, `SweepRunnerTest`, thread-safe `LoginAttemptTracker` |
| Enums, records, Java Time, generics, streams | `docs/java-concepts.md` → Additional Core Java |

### C. Database integration / JDBC (8)

| Expectation | Evidence |
|---|---|
| MySQL via JDBC, PreparedStatement only | `dao/Jdbc.java`; all DAOs; `JdbcTest` shows injection text bound as data |
| Transactions, commit/rollback | `dao/TransactionManager.java`; used by every write in services; `TransactionManagerTest`, `TransactionRollbackIT` |
| Foreign keys, constraints | `database/01_schema.sql` (FK, UNIQUE, CHECK, generated-column uniqueness) |
| Connection management and pooling | HikariCP in `config/DataSourceFactory.java`; try-with-resources; pool closed on shutdown |
| DAO classes | `dao/*Dao.java` |
| Init, seed, verification scripts | `database/00–06`, `init_all.sql`, `init_production.sql`, `database/README.md` |
| Safe error handling | SQL errors → generic 500 with logged detail; constraint → 409 |

### D. Servlets / web integration (7)

| Expectation | Evidence |
|---|---|
| Servlets and routing | `servlet/*Servlet.java`, `ApiServlet`, `Route` |
| Login / logout, HttpSession | `AuthServlet` (session id regeneration, invalidation) |
| Role-based authorisation | `AccessPolicy` (services), `AuthFilter` + `PageAccessRules` (pages); `AccessPolicyTest`, `SecurityFiltersTest`, `ApiServletIntegrationTest` |
| Validation, status codes, redirects | `Input`; 400/401/403/404/409/429/503 via exception hierarchy; login redirect with safe `next` |
| Secure form handling | CSRF filter, JSON-only bodies with size limit |

## Review 2 (17 marks)

### A. Code quality & testing (10)

| Expectation | Evidence |
|---|---|
| Naming, readability, package structure, separation of concerns | `docs/architecture.md` |
| Reusable services | Shared `TransactionManager`, `ActivityService`, `AlertService`, `Input`, `Json`, frontend `core.js` |
| Automated unit tests | 26 unit test classes / 141 tests (`docs/testing.md`) |
| Integration tests | 5 MySQL `*IT` classes + servlet/filter integration tests without a container |
| Validation, authorisation, transaction tests | `IncidentRulesTest`, `InputTest`, `AccessPolicyTest`, `ComplaintAccessTest`, `ReportAuthorizationTest`, `TransactionManagerTest`, `TransactionRollbackIT`, `ComplaintOwnershipIT` |
| Instructions | `docs/testing.md` |

### B. Teamwork (5)

`docs/team-guide.md` explains how a team can divide the modules, branch naming, review rules and the CI workflow (`.github/workflows/build.yml`). Team members and their contributions must be filled in by the team; nothing has been invented.

### C. Innovation (2)

| Feature | Evidence |
|---|---|
| Digital twin | `DigitalTwinService`, `twin.js` (layers, filters, zone details, labelled schematic) |
| Scenario simulation with explanations | 6 simulators with before/after metrics, affected zones, resource needs, recommendations, assumptions |
| Concurrent vulnerability sweep | `SweepRunner` ranks every zone/road by impact |
| City health indicators | `CityHealthCalculator` (city and per-zone, with component explanations) |
| Resource readiness | `ReadinessCalculator`, PriorityQueue resource suggestions with ETA |
| Incident prioritisation | `IncidentTriage` |
