# UrbanSync — Smart City Digital Twin & Decision Simulation Platform

UrbanSync gives city administrators and planners one operational picture of the city — incidents, traffic, response units and citizen complaints — and lets them test a decision with an explainable what-if simulation before acting. Residents report problems and follow their own complaints.

One Java web application: **Java 21 · Jakarta Servlets on Tomcat 10.1 · JDBC + HikariCP · MySQL 8 · HTML/CSS/JavaScript (no build step) · JUnit 5 · one WAR**.

![City overview in dark mode](docs/screenshots/dashboard-dark.png)

More: [sign-in](docs/screenshots/login.png), [digital twin](docs/screenshots/digital-twin.png), [simulation result](docs/screenshots/simulation.png), [resident view on a phone](docs/screenshots/resident-mobile.png).

## Features

- **City overview** — City Health Score with explained components, KPIs, zone status, 7/14/30-day trends, critical alerts, PriorityQueue dispatch queue, resource readiness, recent activity and simulations. Every figure is calculated from database records.
- **Incidents** — create, edit, search, filter, sort, paginate; status workflow with allowed transitions; priority changes; history; delete (admin). Dispatch order from a `PriorityQueue` (severity → urgency → people affected → age → id).
- **Resources** — ambulances, fire engines, police, utility and emergency-support units; maintenance/offline status; transactional assign and release (no double assignment, enforced in code and by the database); readiness and utilisation; ranked suggestions per incident.
- **Traffic** — roads with capacity and volume, one shared traffic-level definition, traffic updates with automatic staff/public alerts, 14-day trends, road records.
- **Complaints** — residents submit and track their own complaints; staff review, prioritise, resolve or escalate them into incidents.
- **Digital twin** — interactive, read-only schematic of zones, roads (traffic-coloured), incidents, units and alerts with layers, filters and zone details. Geometry is labelled illustrative.
- **Simulations** — road closure, heavy rain, major fire, power failure, water shortage, major accident: before/after comparisons, affected zones, road impacts, resource needs, recommendations and stated assumptions; stored history; **concurrent vulnerability sweep** over every zone or road on a bounded thread pool.
- **Alerts, activity log, CSV reports, users, settings, profile, light/dark theme.**
- **Security** — BCrypt, session fixation protection, CSRF tokens, CSP and security headers, role checks on every endpoint, resident ownership checks, login throttling, parameterised SQL, no stack traces to users.

## Quick start (Windows)

Prerequisites: JDK 21, Maven 3.9+, MySQL 8.0.16+, Apache Tomcat 10.1 (details: `docs/deployment.md`). Use **Command Prompt**.

```bat
:: 1. Database (edit the password in database\00_create_database.sql first)
cd C:\path\to\UrbanSync
mysql -u root -p < database\00_create_database.sql
mysql -u root -p urbansync < database\init_all.sql

:: 2. Build (runs the unit tests) -> target\urbansync.war
mvn clean package

:: 3. Tell Tomcat how to reach MySQL: copy deploy\setenv.bat.example to
::    <TOMCAT>\bin\setenv.bat and fill in the password from step 1.

:: 4. Deploy and start
copy target\urbansync.war "C:\apache-tomcat-10.1.x\webapps\"
"C:\apache-tomcat-10.1.x\bin\startup.bat"
```

Open **http://localhost:8080/urbansync/** and sign in:

| Email | Role |
|---|---|
| `admin@urbansync.local` | Administrator |
| `planner@urbansync.local` | City planner |
| `resident@urbansync.local` / `resident2@urbansync.local` | Residents |

Demo password for all: **`UrbanSync#Demo2026`**. Demo accounts are blocked automatically when `URBANSYNC_ENV=production`.

## Tests

```bat
:: Unit + servlet/filter integration tests (no database needed)
mvn clean test

:: Plus the MySQL integration tests (setup in docs\testing.md)
mvn clean verify -Pintegration

:: Multithreading demonstration (after mvn test or mvn package)
java -cp target\classes com.urbansync.simulation.ConcurrencyDemo
```

## Project structure

```
UrbanSync/
├── pom.xml                      Maven build -> target/urbansync.war
├── Dockerfile                   optional container build for cloud hosts
├── .env.example                 configuration template (no secrets)
├── database/                    00-06 SQL scripts, init_all.sql, init_production.sql, README.md
├── deploy/                      setenv.bat/.sh and properties templates for Tomcat
├── docs/                        requirements, architecture, java-concepts, testing,
│                                deployment, review-rubric-mapping, team-guide
├── .github/workflows/build.yml  CI: compile, test, package
└── src/
    ├── main/java/com/urbansync/
    │   ├── config/       AppConfig, DataSourceFactory, AppContext, lifecycle
    │   ├── model/        entities, enums, records
    │   ├── dto/          filters, paging
    │   ├── dao/          JDBC DAOs, TransactionManager
    │   ├── service/      business logic, IncidentTriage (PriorityQueue)
    │   ├── analytics/    city health, readiness, geometry
    │   ├── simulation/   snapshot, 6 scenarios, SweepRunner (ExecutorService)
    │   ├── security/     BCrypt, access policy, tokens, throttling
    │   ├── filter/       headers, startup guard, auth, CSRF
    │   ├── servlet/      JSON API and error pages
    │   ├── exception/    exception hierarchy
    │   ├── util/         JSON, input validation, CSV
    │   └── tools/        HashPasswordTool
    ├── main/webapp/      login, password pages, app/*.html, assets (css, js, images), WEB-INF/web.xml
    └── test/java/        unit tests, servlet/filter tests, MySQL *IT tests
```

## Documentation

| Document | Contents |
|---|---|
| [`docs/requirements.md`](docs/requirements.md) | Problem, users, functional and non-functional requirements |
| [`docs/architecture.md`](docs/architecture.md) | Layers, request flow, security and concurrency design |
| [`docs/java-concepts.md`](docs/java-concepts.md) | Where each Core Java concept is implemented |
| [`docs/testing.md`](docs/testing.md) | Test inventory, commands, integration test setup, manual checklist |
| [`docs/deployment.md`](docs/deployment.md) | Build, Tomcat configuration, local and live deployment, troubleshooting |
| [`docs/review-rubric-mapping.md`](docs/review-rubric-mapping.md) | Review criteria → evidence |
| [`docs/team-guide.md`](docs/team-guide.md) | Module ownership, workflow, feature checklist |
| [`database/README.md`](database/README.md) | Scripts, demo accounts, creating real accounts, schema |

## Uploading to GitHub

```bat
cd C:\path\to\UrbanSync
git init
git add .
git commit -m "UrbanSync smart city platform"
git branch -M main
git remote add origin https://github.com/<your-user>/UrbanSync.git
git push -u origin main
```

Create the empty repository on github.com first (no README). `.gitignore` keeps `target/`, `setenv.bat`, `.env` and IDE files out of Git; check `git status` before committing that no password file is listed.

## Known limitations

- No e-mail/SMS: password-reset links are written to the Tomcat log in development mode or issued by an administrator.
- The digital twin is a schematic, not a geographic map; traffic data is entered by staff or seeded, not streamed from sensors.
- Simulations are deterministic, rule-based estimates with documented formulas — not calibrated forecasts.
- Login throttling is in memory (per server instance) and resets when Tomcat restarts.
- Sessions are not shared between multiple Tomcat instances (single-instance deployment).
