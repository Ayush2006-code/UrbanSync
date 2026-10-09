# Core Java concepts — where to find them

Every entry points to real, working code (paths relative to `src/main/java/com/urbansync/`).

## Object-oriented programming

| Concept | Where | What to show the examiner |
|---|---|---|
| Encapsulation | `model/Incident.java`, `model/User.java`, all entities | Private fields with getters/setters; `User.toJson()` deliberately omits `passwordHash` |
| Inheritance | `model/BaseEntity.java` → `User`, `Zone`, `Road`, `Incident`, `Resource`, `Complaint`, `Alert` | Common id/createdAt and `toJson()` extended with `super.toJson()` |
| Inheritance (2) | `simulation/AbstractScenarioSimulator.java` → 6 classes in `simulation/scenarios/` | Shared helpers + Template Method (`simulate()` is `final`, subclasses implement `run()`) |
| Inheritance (3) | `exception/UrbanSyncException.java` → 9 exceptions | Each subclass declares its HTTP status and error code |
| Polymorphism | `SimulatorRegistry.get(type).simulate(...)` in `service/SimulationService.java` | Same call, six behaviours |
| Polymorphism (2) | `servlet/ApiServlet.writeError(resp, UrbanSyncException e)` | `e.httpStatus()` / `e.errorCode()` resolved at runtime — no `instanceof` chain |
| Abstraction | `simulation/ScenarioSimulator.java` (interface), `AbstractScenarioSimulator` (abstract class), `UrbanSyncException` (abstract methods) | |
| Interfaces | `ScenarioSimulator`, `util/JsonSerializable`, `dao/Jdbc.RowMapper`, `dao/TransactionManager.SqlWork` (functional interfaces used with lambdas) | |
| Constructors | Constructor injection in every service, e.g. `IncidentService(...)`; protected constructors in abstract classes; private constructors in utility classes | |
| Access modifiers | `private` fields, `protected` template hooks (`run`), package-private DAO helpers (`Jdbc.bind`) tested from the same package, `public` APIs | |
| Separation of responsibilities | Layering: servlet → service → dao; pure calculators in `analytics` | See `docs/architecture.md` |

## Collections framework

| Collection | Where | Purpose |
|---|---|---|
| `List` | everywhere (`IncidentDao.search`, `SimulationResult.metrics`) | ordered results; `List.copyOf` for immutable copies |
| `Map` / `LinkedHashMap` / `HashMap` | `Json`, `DashboardService.summary`, `TrafficModel` volumes | JSON objects keep insertion order; look-ups by id |
| `EnumMap` | `AccessPolicy` (permission → roles), `SimulatorRegistry`, `IncidentDao.countActiveBySeverity`, `ReadinessCalculator` | fast, ordered enum keys |
| `Set` / `EnumSet` | `IncidentStatus.allowedNext()`, `AccessPolicy.permissionsOf`, `ActivityService.OPERATIONAL_TYPES` | transitions, permission sets, whitelists |
| `TreeSet` | `SweepRunner` (sorted distinct worker thread names) | |
| `PriorityQueue` | `service/IncidentTriage.java`, `service/ResourceService.suggestions` | see below |
| `ConcurrentHashMap` | `security/LoginAttemptTracker.java` | thread-safe counters with atomic `compute` |
| `ArrayBlockingQueue` | `simulation/SimulationExecutors.java` | bounded work queue of the thread pool |
| Iteration / sorting / filtering / searching | `IncidentTriage.rank` (poll loop), `Comparator` chains, streams in `ReadinessCalculator` (`groupingBy`, `counting`), `DigitalTwinService`, `TrafficService.list` level filter, `zones.find(...)` | |

## Priority-based incident management (`service/IncidentTriage.java`)

```java
Comparator<Incident> PRIORITY_ORDER = Comparator
    .comparingInt((Incident i) -> i.getSeverity().rank()).reversed()      // 1. severity
    .thenComparing(Comparator.comparingInt(Incident::getUrgency).reversed()) // 2. urgency
    .thenComparing(Comparator.comparingInt(Incident::getAffectedPeople).reversed()) // 3. people affected
    .thenComparing(Incident::getCreatedAt, ...)                             // 4. older first
    .thenComparingLong(Incident::getId);                                    // 5. unique tie-breaker
```

- `buildQueue` offers active incidents into a `PriorityQueue<Incident>(PRIORITY_ORDER)`.
- `next()` = `peek()`: the incident a dispatcher should handle now (shown on the dashboard and Incidents → Dispatch queue).
- `rank()` drains a copy with `poll()` to produce the full processing order with a human-readable reason per incident.
- Tests: `IncidentTriageTest` proves every rule and the deterministic tie-break on shuffled input.

A second `PriorityQueue` in `ResourceService.suggestions` ranks available units for an incident (matching type first, then estimated arrival, then code).

## Exception handling

- Custom hierarchy in `exception/` with HTTP semantics.
- Input validation: `util/Input` + `util/Validator` collect field errors → `ValidationException` (400) shown next to form fields.
- Database errors: `TransactionManager.translate` turns `SQLIntegrityConstraintViolationException` into `ConflictException` (409) and any other `SQLException` into `DataAccessException` (500, generic message, details logged).
- Transaction failure handling: rollback on any exception, rollback failure attached with `addSuppressed`, auto-commit restored, connection always closed (`finally`).
- Resource cleanup: try-with-resources for every `PreparedStatement`/`ResultSet` (`dao/Jdbc.java`), config file streams (`AppConfig.loadFile`).
- User-facing messages: `ApiServlet.service` catches everything; unexpected errors get a reference id instead of a stack trace.

## Multithreading (`simulation/SweepRunner.java`, `simulation/SimulationExecutors.java`)

- **What:** a vulnerability sweep runs one scenario for every zone (or open road) at once and ranks them.
- **Why concurrency:** each target is an independent CPU-bound calculation.
- **How:** bounded `ThreadPoolExecutor` (fixed threads, `ArrayBlockingQueue(64)`, `AbortPolicy`), named daemon threads, `invokeAll(tasks, timeout)`, results read through `Future.get()`; `ExecutionException`, `CancellationException` (timeout) and `InterruptedException` handled per task; `RejectedExecutionException` → HTTP 503.
- **Safety:** tasks read the immutable `CitySnapshot` (records + `List.copyOf` + unmodifiable maps) and create private `TrafficModel` objects (thread confinement). They never write shared state or the database.
- **Shutdown:** `SimulationExecutors.shutdown` → `shutdown()`, `awaitTermination`, `shutdownNow()`; called from `AppContext.close()` when Tomcat stops the application.
- **Reproducible demo:** `simulation/ConcurrencyDemo.java` (no database needed):

```bat
mvn -q compile
java -cp target\classes com.urbansync.simulation.ConcurrencyDemo
```

It prints which worker thread evaluated each zone, proves that the concurrent and sequential results are identical, and shows the pool terminating.

Other thread-safety: `LoginAttemptTracker` (concurrent request threads; tested with 8 threads), `RequestContext` (`ThreadLocal` cleared in `finally`), `AppBootstrap` (`synchronized` start/stop, `volatile` state).

## Additional Core Java

| Feature | Where |
|---|---|
| Enums with fields/behaviour | `Severity` (rank, health weight), `IncidentStatus` (transition table), `TrafficLevel` (classification), `RoadEnums.Status` (capacity factor), `Role` (home page), `ScenarioType` (target kind) |
| Records / immutable value objects | `SessionUser`, `Records.*`, `PageRequest` (compact constructor clamps values), `PageResult<T>`, `CitySnapshot.ZoneState/RoadState/...`, `SimulationResult` and nested records, `HealthScore` |
| Java Time API | `Instant`, `Duration`, `Clock` (injected for testable time in `LoginAttemptTracker`, `AuthService`), `LocalDate` series in dashboards |
| Generics | `PageResult<T>` with `map(Function<T,R>)`, `Jdbc.query(..., RowMapper<T>)`, `TransactionManager.inTransaction(SqlWork<T>)`, `Input.enumValue(Class<E>)` |
| Lambdas & streams | DAO row mappers, `Collectors.groupingBy` in `ReadinessCalculator`, stream pipelines in services |
| Switch expressions & pattern matching | `JsonParser.readValue`, `IncidentStatus.allowedNext`, `Json.write` (`instanceof` patterns) |
| Text blocks | SQL in every DAO |
| Reflection | `Json.writeRecord` (record components) |
