<div align="center">

# 🏙️ UrbanSync

### Smart City Digital Twin & Decision Simulation Platform

**One city. One operational picture. Better-informed decisions.**

An integrated Java web application designed to bring essential city operations into one unified digital workspace. Monitor incidents, traffic, emergency resources and citizen complaints while exploring rule-based simulations to support better-informed urban decisions.

<br>

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Jakarta Servlet](https://img.shields.io/badge/Jakarta-Servlet%206.0-007396?style=for-the-badge)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.10-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![JUnit](https://img.shields.io/badge/Testing-JUnit%205-25A162?style=for-the-badge)
![Tomcat](https://img.shields.io/badge/Apache-Tomcat%2010.1-F8DC75?style=for-the-badge&logo=apachetomcat&logoColor=black)

<br>

[Platform Overview](#-project-overview) ·
[Features](#-key-features) ·
[Architecture](#-system-architecture) ·
[Installation](#-installation--setup) ·
[Testing](#-testing--quality-assurance) ·
[Team](#-project-team)

</div>

---

# 📌 Project Overview

UrbanSync is a Smart City Management System developed to simplify the monitoring and coordination of essential urban operations through a centralized web-based platform.

Traditional city-management workflows can involve disconnected information, separate operational processes and limited visibility into city conditions.

UrbanSync addresses this challenge by providing a unified platform where administrators, planners and residents can interact with different city-management services according to their roles.

The application combines operational dashboards, incident management, traffic information, resource coordination, citizen complaint management, analytics, a schematic Digital Twin and rule-based scenario simulations.

### 🎯 Project Vision

To create a centralized digital environment that improves operational visibility, supports coordination and helps city planners explore possible decisions before taking action.

### Main Goals

- Centralize important city-management operations.
- Improve visibility into incidents and operational conditions.
- Support emergency-resource monitoring and coordination.
- Provide a structured complaint-management experience for residents.
- Enable planners to explore different operational scenarios.
- Present useful city-level information through dashboards and analytics.

---

# 🖥️ Application Preview

<div align="center">
---

# 📸 Application Screenshots

Explore the different interfaces and functional areas of UrbanSync.

<div align="center">

### 🔐 Login Interface

<img src="docs/screenshots/login.png" width="90%" alt="UrbanSync Login">

<sub>Secure entry point for role-based application access.</sub>

<br><br>

### 📊 City Operations Dashboard

<img src="docs/screenshots/dashboard-dark.png" width="90%" alt="UrbanSync Dashboard">

<sub>Centralized city overview, operational indicators and resource readiness.</sub>

<br><br>

### 🌐 Digital Twin

<img src="docs/screenshots/digital-twin.png" width="90%" alt="UrbanSync Digital Twin">

<sub>Schematic city visualization and zone-level operational information.</sub>

<br><br>

### 🧠 Scenario Simulation

<img src="docs/screenshots/simulation.png" width="90%" alt="UrbanSync Simulation">

<sub>Rule-based scenario exploration for urban operational planning.</sub>

<br><br>

### 📱 Resident Mobile Interface

<img src="docs/screenshots/resident-mobile.png" width="70%" alt="UrbanSync Resident Mobile Interface">

<sub>Resident-facing interface for citizen services and complaint workflows.</sub>

</div>

## City Operations Dashboard

<img src="docs/screenshots/dashboard-dark.png" alt="UrbanSync City Operations Dashboard" width="95%">

<sub>Centralized city overview · Operational indicators · Alerts · Resource readiness</sub>

</div>

---

# ✨ Key Features

UrbanSync is organized around multiple functional modules.

## 1. 📊 City Dashboard

The dashboard provides a centralized overview of important city operations.

**Key capabilities:**
- City-level operational overview.
- Health and status indicators.
- Incident and complaint summaries.
- Resource-readiness information.
- Operational alerts and activity visibility.
- Quick access to major application modules.

## 2. 🚨 Incident Management

Supports the monitoring and management of urban incidents.

**Key capabilities:**
- Incident records and status tracking.
- Incident information and categorization.
- Operational visibility for administrators and planners.
- Support for incident-related workflows.

## 3. 📝 Citizen Complaint Management

Provides a resident-facing complaint workflow.

**Key capabilities:**
- Complaint submission.
- Complaint information and status tracking.
- Resident complaint history.
- Administrative visibility into complaint records.

## 4. 🚑 Emergency Resource Management

Helps monitor and coordinate resources associated with city operations.

**Key capabilities:**
- Resource information management.
- Resource availability and readiness visibility.
- Resource coordination.
- Operational monitoring.

## 5. 🚦 Traffic Management

Provides a dedicated workspace for traffic-related information.

**Key capabilities:**
- Traffic information management.
- Traffic-condition visibility.
- Support for traffic-related operational scenarios.
- Planning-oriented traffic workflows.

## 6. 🌐 Digital Twin

UrbanSync includes a schematic Digital Twin representation of city information.

**Key capabilities:**
- Visual representation of city zones.
- City-level status information.
- Zone-oriented operational visibility.
- Support for understanding connected city information.

> Note: The current Digital Twin is a schematic representation, not a geographically accurate GIS-based city model.

## 7. 🧠 Scenario Simulation Engine

The simulation module allows planners to explore rule-based what-if scenarios.

**Current scenarios include:**

| Scenario | Purpose |
|---|---|
| Heavy Rain | Explore possible operational impacts of heavy rainfall. |
| Major Accident | Explore incident-response scenarios. |
| Major Fire | Explore emergency-response situations. |
| Power Failure | Explore operational impacts of power disruption. |
| Road Closure | Explore traffic-related changes. |
| Water Shortage | Explore resource and service-related situations. |

The current simulation engine is deterministic and rule-based. It is designed for scenario exploration rather than calibrated real-world forecasting.

## 8. 📈 Analytics & Reporting

Provides visibility into city-level information and operational indicators.

**Key capabilities:**
- City health calculations.
- Resource-readiness indicators.
- Operational summaries.
- Reports and activity information.
- Decision-support information.

---

# 👥 Role-Based Access Control

UrbanSync provides three primary user roles with different application experiences.

| Role | Description | Main Responsibilities |
|---|---|---|
| Admin | Administrative user | User management, system administration and operational oversight. |
| Planner | City planning user | City monitoring, traffic, resources and scenario simulations. |
| Resident | Citizen-facing user | Complaint submission and personal complaint tracking. |

### Role-Based Workflow

```text
                  URBANSYNC
                      |
             Authentication
                      |
             Role Identification
                      |
          +-----------+-----------+
          |           |           |
        ADMIN       PLANNER     RESIDENT
          |           |           |
      Management   Planning    Complaints
      Operations   Simulations   Tracking
          |           |           |
          +-----------+-----------+
                      |
              Centralized Platform
```

---

# 🏗️ System Architecture

UrbanSync follows a layered Java web application architecture.

The architecture separates browser interaction, request handling, business logic, database access and persistence.

### Architecture Diagram

```text
                 USER / WEB BROWSER
                         |
                         |
                  HTML / CSS / JS
                         |
                         |
                 APACHE TOMCAT
                         |
                         |
                JAKARTA SERVLETS
                         |
                         |
                BUSINESS LOGIC
                    SERVICES
                         |
                         |
                   DAO LAYER
                         |
                         |
                     JDBC
                         |
                         |
                   MYSQL 8.0
                         |
                         |
                  DATABASE TABLES
```

### Architecture Components

| Layer | Technology | Responsibility |
|---|---|---|
| Presentation | HTML, CSS, JavaScript | User interface and interaction. |
| Web Layer | Jakarta Servlets 6.0 | HTTP request and response handling. |
| Business Layer | Java | Application logic and workflows. |
| Data Access | JDBC and DAO | Database operations and data access. |
| Database | MySQL 8.0 | Persistent application data. |
| Application Server | Apache Tomcat 10.1 | Web application deployment and execution. |

### Design Approach

- Modular Java application structure.
- Separation of web, business and data-access responsibilities.
- JDBC-based database connectivity.
- DAO-based data-access organization.
- Maven-based dependency and build management.

---

# 🛠️ Technology Stack

| Technology | Version / Details | Purpose |
|---|---|---|
| Java | 21 | Backend application development. |
| Jakarta Servlet | 6.0 | Server-side request processing. |
| MySQL | 8.0 | Relational database management. |
| JDBC | Java Database Connectivity | Database communication. |
| HTML5 | — | Application structure. |
| CSS3 | — | Styling and layouts. |
| JavaScript | — | Client-side interaction. |
| Apache Maven | 3.10.0 | Dependency management and build automation. |
| Apache Tomcat | 10.1 | Servlet container and deployment. |
| JUnit 5 | — | Automated testing. |

---

# 📂 Project Structure

The repository is organized to keep application code, database resources, testing and documentation manageable.

```text
UrbanSync/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── Application Java Packages
│   │   │
│   │   ├── resources/
│   │   │
│   │   └── webapp/
│   │       ├── WEB-INF/
│   │       ├── CSS/
│   │       ├── JavaScript/
│   │       └── Application Web Resources
│   │
│   └── test/
│       └── java/
│           └── Automated Test Classes
│
├── database/
│   ├── Database Setup Scripts
│   ├── Schema Scripts
│   ├── Seed Data
│   └── README.md
│
├── docs/
│   ├── screenshots/
│   ├── review-rubric-mapping.md
│   ├── team-guide.md
│   ├── testing.md
│   └── traceability-matrix.md
│
├── pom.xml
├── .gitignore
└── README.md
```

*Note: This is a high-level representation. Refer to the repository for the exact package names and complete directory structure.*

---

# ⚙️ Installation & Setup

Follow these steps to configure UrbanSync on a local machine.

## Prerequisites

Install the following software before running the application.

| Software | Required Version |
|---|---|
| Java JDK | 21 |
| Apache Maven | 3.10.0 |
| MySQL Server | 8.0 |
| Apache Tomcat | 10.1 |
| Git | Latest stable version |
| Web Browser | Modern browser |

### Step 1: Clone the Repository

Open a terminal and execute:

```bash
git clone https://github.com/Ayush2006-code/UrbanSync.git
```

Navigate into the project directory:

```bash
cd UrbanSync
```

### Step 2: Verify Java and Maven

Check Java:

```bash
java -version
```

Check Maven:

```bash
mvn -version
```

Ensure that Java 21 and Maven are correctly configured.

### Step 3: Configure MySQL

1. Start the MySQL server.
2. Open the project's `database/README.md`.
3. Follow the documented database creation and SQL script execution order.
4. Configure the application's database connection using the configuration method documented in the project.
5. Verify that the application can connect to the database.

**Important:** Do not commit actual database passwords, private credentials or production connection details to GitHub.

### Step 4: Build the Application

From the project root directory, run:

```bash
mvn clean package
```

This command cleans previous build output, compiles the application, runs the configured tests and packages the application.

The generated WAR file is:

```text
target/urbansync.war
```

### Step 5: Deploy to Apache Tomcat

1. Ensure Apache Tomcat 10.1 is installed and running.
2. Copy the generated WAR file into Tomcat's `webapps` directory.
3. Allow Tomcat to deploy the application.
4. Open the application in your browser.

Default local application address:

```text
http://localhost:8080/urbansync/
```

### Step 6: Sign In

Use the demo accounts and setup instructions documented in:

```text
database/README.md
```

The project documentation describes the available Admin, Planner and Resident demo-account setup.

---

# 🧪 Testing & Quality Assurance

Testing is an important part of UrbanSync development.

The project uses Maven and JUnit-based automated tests.

### Verified Automated Test Results

The following results were recorded during the local Maven test execution on 5 December 2026.

| Metric | Result |
|---|---:|
| Test Classes | 28 |
| Total Tests | 154 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build Status | SUCCESS |

### Run Tests

Execute:

```bash
mvn clean test
```

### Build the WAR Package

Execute:

```bash
mvn clean package
```

### Test Coverage Documentation

For additional testing information, refer to:

- `docs/testing.md`
- `docs/traceability-matrix.md`

> The results above represent the recorded automated test execution. They should not be interpreted as proof that every possible manual workflow, security scenario or production integration has been tested.

---

# 🔐 Security & Access Considerations

UrbanSync includes role-based application access and server-side authentication workflows.

The project also uses a relational database for persistent application information.

Important implementation considerations:

- Role-based access for Admin, Planner and Resident.
- Server-side request handling through Jakarta Servlets.
- Database access through JDBC and DAO components.
- Application session management.
- Separation of database credentials from publicly shared source code.

The application has undergone development-level code review. It has not undergone a formal independent penetration test.

---

# 🚀 Future Enhancements

UrbanSync provides a foundation for additional smart-city capabilities.

Potential future improvements include:

### 1. Real-Time Data Integration
- Integration with live traffic feeds.
- IoT-based sensor information.
- Real-time emergency updates.

### 2. Advanced Digital Twin
- Geo-accurate city mapping.
- Interactive map layers.
- Live operational data visualization.

### 3. Intelligent Simulation
- Data-driven scenario models.
- Predictive analytics.
- Simulation calibration using real-world datasets.

### 4. Communication Integration
- Email notifications.
- SMS alerts.
- Real-time operational notifications.

### 5. Advanced Analytics
- Historical trend analysis.
- Resource-demand forecasting.
- More comprehensive city-performance indicators.

---

# ⚠️ Current Scope & Limitations

To maintain transparency, the following limitations apply to the current implementation:

| Area | Current Implementation |
|---|---|
| Digital Twin | Schematic representation; not geo-accurate. |
| Traffic Information | Manually entered or seeded data; not live sensor data. |
| Simulations | Deterministic, rule-based scenarios; not calibrated forecasts. |
| Notifications | Direct email/SMS delivery is not integrated. |
| Login Throttling | In-memory implementation; resets after Tomcat restart. |
| Session Management | Sessions are not shared across multiple Tomcat instances. |
| Security Testing | Development-level code review; no formal penetration test. |

These limitations also define possible areas for future development.

---

# 📚 Documentation

Additional project documentation is available in the repository.

| Document | Description |
|---|---|
| `database/README.md` | Database setup and demo-account documentation. |
| `docs/testing.md` | Automated testing and test execution details. |
| `docs/team-guide.md` | Team information and project responsibilities. |
| `docs/traceability-matrix.md` | Requirement-to-feature traceability. |
| `docs/review-rubric-mapping.md` | Project mapping against the review rubric. |

---

# 👨‍💻 Project Team

UrbanSync was developed as an academic project by a four-member team.

| Team Member | Admission Number | Role |
|---|---|---|
| Ayush Kumar | 25SCSE1180583 | Project Lead & Sole Primary Developer |
| Ayush Kumar Vats | 25SCSE1180596 | Team Member |
| Sahil Kumar | 25SCSE1410251 | Team Member |
| Adarsh Kumar Srivastava | 25SCSE1410421 | Team Member |

**Development Contribution:** The software development and implementation were independently carried out by Ayush Kumar. The other team members are listed as project team members; their listing does not imply software-development contributions.

---

# 📌 Project Information

| Attribute | Details |
|---|---|
| Project Name | UrbanSync |
| Project Category | Java Web-Based Application |
| Domain | Smart City Management |
| Backend | Java |
| Web Technology | Jakarta Servlets |
| Database | MySQL |
| Application Server | Apache Tomcat |
| Build System | Maven |
| Repository | GitHub |

---

# 🔗 Repository

<div align="center">

### Explore the UrbanSync Source Code

[![GitHub Repository](https://img.shields.io/badge/GitHub-UrbanSync-181717?style=for-the-badge&logo=github)](https://github.com/Ayush2006-code/UrbanSync)

**Repository:**  
https://github.com/Ayush2006-code/UrbanSync

</div>

---

<div align="center">

# 🌆 UrbanSync

### Building a more connected and coordinated urban environment.

**One city. One operational picture. Better-informed decisions.**

<br>

Developed with Java · Jakarta Servlets · MySQL

</div>
