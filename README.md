<div align="center">

# 🏙️ UrbanSync

### Smart City Digital Twin & Decision Simulation Platform

**One city. One operational picture. Better-informed decisions.**

An integrated Java web application for monitoring urban incidents, traffic,
emergency resources and citizen complaints—with explainable simulations
to evaluate potential decisions before acting.

<br>

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Jakarta Servlets](https://img.shields.io/badge/Jakarta-Servlets-007396?style=for-the-badge)](https://jakarta.ee/)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Maven](https://img.shields.io/badge/Maven-Build-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)](https://maven.apache.org/)
[![JUnit 5](https://img.shields.io/badge/Tests-JUnit%205-25A162?style=for-the-badge)](https://junit.org/junit5/)

<br>

[Explore Features](#-platform-capabilities) ·
[Architecture](#-architecture) ·
[Quick Start](#-quick-start) ·
[Testing](#-testing) ·
[Documentation](#-documentation)

</div>

---

## 🖥️ The Platform

UrbanSync brings important city operations into one administrative workspace.
City staff can review incidents, understand traffic conditions, coordinate
response resources and track complaints. Planners can run rule-based
what-if simulations to compare potential impacts before making decisions.

Residents can report problems and follow their own complaints.

<div align="center">

### City Operations Dashboard

[![UrbanSync Dashboard](https://raw.githubusercontent.com/Ayush2006-code/UrbanSync/main/docs/screenshots/dashboard-dark.png)](https://github.com/Ayush2006-code/UrbanSync/blob/main/docs/screenshots/dashboard-dark.png)

<sub>City overview · Health indicators · Operational alerts · Resource readiness</sub>

</div>

### Explore the interface

<table>
<tr>
<td width="50%" valign="top">

#### 🔐 Sign-in

[![Sign-in screen](https://raw.githubusercontent.com/Ayush2006-code/UrbanSync/main/docs/screenshots/login.png)](https://github.com/Ayush2006-code/UrbanSync/blob/main/docs/screenshots/login.png)

</td>
<td width="50%" valign="top">

#### 🌐 Digital Twin

[![Digital Twin](https://raw.githubusercontent.com/Ayush2006-code/UrbanSync/main/docs/screenshots/digital-twin.png)](https://github.com/Ayush2006-code/UrbanSync/blob/main/docs/screenshots/digital-twin.png)

</td>
</tr>
<tr>
<td width="50%" valign="top">

#### 🧪 Simulation Results

[![Simulation results](https://raw.githubusercontent.com/Ayush2006-code/UrbanSync/main/docs/screenshots/simulation.png)](https://github.com/Ayush2006-code/UrbanSync/blob/main/docs/screenshots/simulation.png)

</td>
<td width="50%" valign="top">

#### 📱 Resident Experience

[![Resident mobile view](https://raw.githubusercontent.com/Ayush2006-code/UrbanSync/main/docs/screenshots/resident-mobile.png)](https://github.com/Ayush2006-code/UrbanSync/blob/main/docs/screenshots/resident-mobile.png)

</td>
</tr>
</table>

---

## ✨ Platform Capabilities

<table>
<tr>
<td width="50%" valign="top">

### 🏙️ City Overview
- City Health Score with explained components
- Zone health and operational indicators
- Traffic and resource-readiness summaries
- Critical alerts and recent activity
- Historical trends and simulation summaries

### 🚨 Incident Management
- Create, edit, search and filter incidents
- Controlled status transitions
- Severity and urgency-based prioritisation
- Incident history and administrative controls
- PriorityQueue-based dispatch ordering

### 🚑 Resource Coordination
- Ambulances, fire engines, police and utility units
- Resource availability and maintenance states
- Transactional assignment and release
- Assignment validation and ranked suggestions
- Readiness and utilisation indicators

</td>
<td width="50%" valign="top">

### 🚦 Traffic Operations
- Road capacity, volume and congestion
- Shared traffic-level classification
- Traffic updates and alerts
- Road records and historical trends

### 🧑‍🤝‍🧑 Citizen Complaints
- Resident complaint submission and tracking
- Staff review and prioritisation
- Resolution and escalation workflows
- Resident ownership checks

### 🌐 Digital Twin
- Interactive schematic city view
- Zones, roads, incidents and resources
- Traffic-coloured roads
- Layers, filters and zone details

### 🧪 Decision Simulation
- Six scenario types
- Before/after comparisons
- Impact summaries and recommendations
- Simulation history
- Concurrent vulnerability sweeps

</td>
</tr>
</table>

### Additional capabilities

- 🔔 Alerts and activity logging
- 📄 CSV reports
- 👥 User and profile management
- ⚙️ Application settings
- 🌓 Light and dark themes
- 🔐 Authentication, authorisation and request protection

---

## 🧪 What-if Simulation Engine

UrbanSync includes six rule-based simulation scenarios.

| Scenario | Intended analysis |
|---|---|
| Road Closure | Potential road and traffic impacts |
| Heavy Rain | Potential disruption across affected zones |
| Major Fire | Incident impact and response-resource needs |
| Power Failure | Potential power-related disruption |
| Water Shortage | Potential water-service impacts |
| Major Accident | Incident and response-resource impacts |

The simulation workflow compares the current snapshot with a simulated outcome
and presents impact information, affected areas, assumptions and recommendations.

```mermaid
flowchart TD
    A["Current City Snapshot"] --> B["Select Scenario"]
    B --> C["Apply Scenario Rules"]
    C --> D["Calculate Potential Impacts"]
    D --> E["Compare Before and After"]
    E --> F["Present Findings"]
    F --> G["Recommendations and History"]
```

> **Model boundary:** Simulations are deterministic, rule-based estimates.
> They are not calibrated forecasts and should not be interpreted as predictions
> from live city sensors.

---

## 🏗️ Architecture

UrbanSync is a layered Java web application packaged as a single WAR.

```mermaid
flowchart TB
    U["Browser UI<br/>HTML · CSS · JavaScript"]
    F["Servlet Filters<br/>Authentication · CSRF · Headers"]
    S["Jakarta Servlets<br/>HTTP and JSON APIs"]
    SV["Service Layer<br/>Business Rules and Workflows"]
    A["Analytics and Simulation<br/>Health · Readiness · What-if"]
    D["DAO Layer<br/>JDBC and Prepared Statements"]
    T["Transaction Manager"]
    P["HikariCP DataSource"]
    M[("MySQL 8<br/>Relational Database")]

    U --> F
    F --> S
    S --> SV
    SV --> A
    SV --> D
    A --> D
    D --> T
    T --> P
    P --> M
```

### Technology stack

| Layer | Technologies |
|---|---|
| Language | Java 21 |
| Web layer | Jakarta Servlets |
| Application server | Apache Tomcat 10.1 |
| Database | MySQL 8 |
| Persistence | JDBC, HikariCP |
| Frontend | HTML, CSS, JavaScript |
| Build and packaging | Maven, WAR |
| Testing | JUnit 5 |
| Security | BCrypt, sessions, CSRF protection, security headers |

### Core Java concepts in practice

- **Object-oriented programming:** domain models, service classes and layered responsibilities
- **Interfaces and abstraction:** contracts between application components
- **Collections and generics:** typed data structures and reusable operations
- **PriorityQueue:** incident dispatch ordering
- **Exceptions:** explicit handling of application and validation errors
- **Concurrency:** bounded thread pool for simulation vulnerability sweeps
- **JDBC and transactions:** database access and multi-step state changes

See [`docs/java-concepts.md`](docs/java-concepts.md) for the project's concept-to-code mapping.

---

## 🔐 Security and Data Integrity

The application includes the following protections:

- BCrypt password hashing
- Session fixation protection
- CSRF tokens
- Content Security Policy and security headers
- Role-based endpoint access checks
- Resident ownership checks
- Login-attempt throttling
- Parameterised SQL statements
- Transactional resource assignment and release
- Generic error responses without exposing stack traces

Security controls should be assessed alongside the application configuration
and deployment environment; a feature list alone is not a security audit.

---

## 🚀 Quick Start

### Prerequisites

Install and configure:

- JDK 21
- Maven 3.9+
- MySQL 8.0.16+
- Apache Tomcat 10.1

See [`docs/deployment.md`](docs/deployment.md) for additional configuration details.

### 1. Get the project

```bash
git clone https://github.com/Ayush2006-code/UrbanSync.git
cd UrbanSync
```

### 2. Configure the database

Open Command Prompt and follow the instructions in:

- [`database/README.md`](database/README.md)
- [`docs/deployment.md`](docs/deployment.md)

Review the SQL setup scripts and configure a local database password before
initialising the database.

**Never commit real passwords, private keys or local environment files.**

### 3. Build the application

```bash
mvn clean package
```

The WAR artifact is generated at:

```text
target/urbansync.war
```

The standard build runs the configured test suite.

### 4. Configure Tomcat

Copy the appropriate example configuration from `deploy/` to the Tomcat
configuration directory. Set the required local database connection properties
using your own environment's values.

Do not commit populated local configuration files.

### 5. Deploy and launch

Copy `target/urbansync.war` into Tomcat's `webapps` directory and start Tomcat.

Open:

**http://localhost:8080/urbansync/**

For troubleshooting, consult [`docs/deployment.md`](docs/deployment.md).

### Demo Accounts

Use these demonstration accounts when running the application in the configured
local demo environment:

| Role | Email | Password |
|---|---|---|
| Administrator | `admin@urbansync.local` | `UrbanSync#Demo2026` |
| Planner | `planner@urbansync.local` | `UrbanSync#Demo2026` |
| Resident | `resident@urbansync.local` | `UrbanSync#Demo2026` |
| Resident (secondary) | `resident2@urbansync.local` | `UrbanSync#Demo2026` |

**Important:** These are demonstration credentials, not production credentials.
Use them only in the intended demo environment. Do not reuse this password for
personal accounts or production systems. Demo-account availability may depend
on the database seed/setup scripts and environment configuration. The repository
does not currently provide a publicly hosted live instance; these credentials
are for a locally configured instance.

---

## 🧪 Testing

### Unit and servlet/filter tests

```bash
mvn clean test
```

### MySQL integration tests

```bash
mvn clean verify -Pintegration
```

Read [`docs/testing.md`](docs/testing.md) before running integration tests.
Configure a dedicated test database and verify the safeguards before execution.

### Concurrency demonstration

```bash
java -cp target/classes com.urbansync.simulation.ConcurrencyDemo
```

### Review 1 verification snapshot

The following results were verified during the Review 1 preparation process:

| Check | Verified result |
|---|---:|
| Java source files | 127 |
| Servlet annotations | 13 |
| Tables in the schema file | 17 |
| Foreign-key declarations | 29 |
| Simulation scenario classes | 6 |
| Unit tests executed in the reported Maven run | 154 |
| Failures / errors in that run | 0 / 0 |
| Build status | `BUILD SUCCESS` |

These are source/build verification results, not a claim that every integration
test has been executed or that every possible application workflow is defect-free.

---

## 📁 Project Structure

```text
UrbanSync/
├── pom.xml
├── Dockerfile
├── .env.example
├── database/
│   ├── SQL setup and migration scripts
│   └── README.md
├── deploy/
│   └── Tomcat configuration templates
├── docs/
│   ├── requirements.md
│   ├── architecture.md
│   ├── java-concepts.md
│   ├── testing.md
│   ├── deployment.md
│   ├── review-rubric-mapping.md
│   └── team-guide.md
├── .github/
│   └── workflows/
│       └── build.yml
└── src/
    ├── main/
    │   ├── java/com/urbansync/
    │   └── webapp/
    └── test/
        └── java/
```

---

## 📚 Documentation

| Document | Purpose |
|---|---|
| [Requirements](docs/requirements.md) | Problem statement, users and requirements |
| [Architecture](docs/architecture.md) | Layers, request flow, security and concurrency |
| [Core Java Concepts](docs/java-concepts.md) | Mapping of Java concepts to implementation |
| [Testing Guide](docs/testing.md) | Test inventory and execution instructions |
| [Deployment Guide](docs/deployment.md) | Setup, Tomcat configuration and troubleshooting |
| [Review Rubric Mapping](docs/review-rubric-mapping.md) | Evaluation criteria and supporting evidence |
| [Team Guide](docs/team-guide.md) | Module ownership and development workflow |
| [Database Guide](database/README.md) | SQL scripts, schema and account setup |

---

## ⚠️ Known Limitations

- No direct email/SMS delivery; password-reset handling depends on the configured environment.
- The Digital Twin is a schematic representation, not a geographically accurate map.
- Traffic data is entered by staff or seeded; it is not streamed from physical sensors.
- Simulations are deterministic, rule-based estimates rather than calibrated forecasts.
- Login throttling is in memory and resets when Tomcat restarts.
- Sessions are not shared across multiple Tomcat instances.

These boundaries are documented so that the application's capabilities are
presented accurately.

---
<div align="center">

### UrbanSync

**Understand the city. Explore the options. Make informed decisions.**

Built with Java · Jakarta Servlets · MySQL · Maven

[Repository](https://github.com/Ayush2006-code/UrbanSync) ·
[Documentation](docs/architecture.md) ·
[Testing Guide](docs/testing.md)

</div>
