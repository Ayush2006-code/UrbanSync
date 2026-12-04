\# UrbanSync – Requirements Traceability Matrix



\## 1. Purpose



This document establishes traceability between UrbanSync's functional requirements, backend implementation, frontend components, database structure and available testing evidence.



It provides a structured reference for project verification and Review 2 evaluation.



\## 2. Requirements Traceability Matrix



| ID | Module / Requirement | Backend Implementation | Frontend Implementation | Testing Evidence |

|---|---|---|---|---|

| TR-01 | Authentication and Login | AuthService.java, AuthServlet.java, PasswordHasher.java | login.js, core.js | PasswordHasherTest, SecurityTokensTest |

| TR-02 | Role-Based Access Control | AccessPolicy.java, PageAccessRules.java, AuthFilter.java | shell.js, core.js | AccessPolicyTest, PageAccessRulesTest, SecurityFiltersTest |

| TR-03 | User Management | UserService.java, UserDao.java, AdminServlet.java | users.js | AppConfigTest, ApiServletIntegrationTest |

| TR-04 | Incident Management | IncidentService.java, IncidentDao.java, IncidentServlet.java | incidents.js | IncidentRulesTest, IncidentTriageTest |

| TR-05 | Resource Management | ResourceService.java, ResourceDao.java, AssignmentRules.java | resources.js | AssignmentRulesTest, ReadinessCalculatorTest |

| TR-06 | Traffic Management | TrafficService.java, RoadDao.java, TrafficServlet.java | traffic.js | StatusRulesTest |

| TR-07 | Complaint Management | ComplaintService.java, ComplaintDao.java, ComplaintServlet.java | complaints.js, resident-complaints.js | ComplaintAccessTest, ComplaintOwnershipIT |

| TR-08 | Dashboard | DashboardService.java, DashboardServlet.java | dashboard.js, charts.js | ApiServletIntegrationTest |

| TR-09 | Digital Twin | DigitalTwinService.java, ZoneDao.java | twin.js | ScenarioSimulatorsTest, SnapshotImmutabilityTest |

| TR-10 | Alert Management | AlertService.java, AlertDao.java, AlertServlet.java | alerts.js | StatusRulesTest |

| TR-11 | Simulation Engine | SimulationService.java, SweepRunner.java, SimulatorRegistry.java | simulations.js | ScenarioSimulatorsTest, SweepRunnerTest |

| TR-12 | City Health Analytics | CityHealthCalculator.java, ReadinessCalculator.java | dashboard.js, charts.js | CityHealthCalculatorTest, ReadinessCalculatorTest |

| TR-13 | Reports and Export | ReportService.java, ReportServlet.java, CsvWriter.java | reports.js | ReportAuthorizationTest, CsvWriterTest |

| TR-14 | Activity Logging | ActivityService.java, ActivityDao.java | activity.js | EntityDaoTest |

| TR-15 | Application Configuration | AppConfig.java, AppContext.java, DataSourceFactory.java | core.js | AppConfigTest |



\## 3. Database Traceability



| ID | Database Component | Implementation Evidence |

|---|---|---|

| DB-01 | Database Schema | database/01\_schema.sql |

| DB-02 | Database Indexes | database/02\_indexes.sql |

| DB-03 | Seed Data | database/03\_seed\_data.sql |

| DB-04 | Demo User Setup | database/04\_demo\_users.sql |

| DB-05 | Database Verification | database/05\_verification.sql |

| DB-06 | Database Initialization | database/README.md |

| DB-07 | JDBC Operations | dao/Jdbc.java |

| DB-08 | Transaction Management | dao/TransactionManager.java |



\## 4. Security and Validation Traceability



| ID | Security Requirement | Implementation | Testing Evidence |

|---|---|---|---|

| SEC-01 | Password Hashing | PasswordHasher.java | PasswordHasherTest |

| SEC-02 | Role-Based Permissions | AccessPolicy.java | AccessPolicyTest |

| SEC-03 | Page Access Protection | PageAccessRules.java, AuthFilter.java | PageAccessRulesTest, SecurityFiltersTest |

| SEC-04 | CSRF Protection | CsrfFilter.java | SecurityFiltersTest |

| SEC-05 | Login Attempt Protection | LoginAttemptTracker.java | LoginAttemptTrackerTest |

| SEC-06 | SQL Injection Protection | Jdbc.java | JdbcTest |

| SEC-07 | Input Validation | Input.java, Validator.java | InputTest |

| SEC-08 | Transaction Rollback | TransactionManager.java | TransactionManagerTest |



\## 5. Core Java Concepts Traceability



| Java Concept | Implementation Evidence |

|---|---|

| Encapsulation | Model classes and private fields |

| Inheritance | BaseEntity and entity hierarchy |

| Polymorphism | ScenarioSimulator and simulator implementations |

| Abstraction | AbstractScenarioSimulator |

| Interfaces | ScenarioSimulator, JsonSerializable |

| Collections | List, Map, Set and Queue implementations |

| PriorityQueue | IncidentTriage.java |

| Exception Handling | exception package and UrbanSyncException hierarchy |

| Multithreading | SweepRunner.java and SimulationExecutors.java |

| JDBC | Jdbc.java and DAO classes |

| Transactions | TransactionManager.java |

| Java Time API | Date and time handling in application modules |

| Streams | Collection processing and sorting operations |

| Enums | Role, IncidentStatus, ResourceStatus and ScenarioType |



Detailed explanations are available in `docs/java-concepts.md`.



\## 6. Automated Testing Results



The following results were obtained from local Maven execution on 05 December 2026.



| Metric | Verified Result |

|---|---:|

| Test Classes | 28 |

| Total Tests Executed | 154 |

| Failures | 0 |

| Errors | 0 |

| Skipped | 0 |

| Maven clean test | BUILD SUCCESS |

| Maven clean package | BUILD SUCCESS |

| WAR Packaging | SUCCESS |



\### Generated Deployment Artifact



File: `target/urbansync.war`



File Size: 12,328,688 bytes.



\### Testing Scope



\- Automated unit tests were executed successfully.

\- Servlet and filter tests are included in the automated test suite.

\- MySQL integration test execution is a separate verification activity.

\- Manual application workflows must be recorded separately after execution.

\- Automated test success does not establish that every possible application workflow is defect-free.



Detailed testing information is available in `docs/testing.md`.



\## 7. Project Architecture Traceability



UrbanSync follows a layered application architecture.



| Layer | Responsibility | Package |

|---|---|---|

| Presentation Layer | User interface and browser interactions | src/main/webapp |

| Servlet Layer | HTTP requests and responses | servlet |

| Service Layer | Business logic and validation | service |

| DAO Layer | Database operations | dao |

| Model Layer | Application entities and domain objects | model |

| Security Layer | Authentication and authorization | security |

| Filter Layer | Request filtering and security controls | filter |

| Analytics Layer | City health and resource readiness calculations | analytics |

| Simulation Layer | Scenario execution and concurrent processing | simulation |

| Configuration Layer | Application initialization and database configuration | config |



\## 8. Review 2 Evidence Mapping



| Review 2 Criterion | Supporting Evidence |

|---|---|

| Code Quality | Layered architecture, reusable services and structured packages |

| Automated Testing | 154 tests executed, 0 failures, 0 errors |

| Application Packaging | Successful Maven WAR packaging |

| Integration Design | DAO, JDBC and transaction management |

| Security | Authentication, authorization, CSRF and validation |

| Documentation | Requirements, architecture, testing and deployment guides |

| Teamwork | docs/team-guide.md |

| Innovation | Digital Twin, scenario simulation, city health analytics and resource readiness |



\## 9. Known Limitations



\- Email and SMS delivery are not directly implemented.

\- Digital Twin is a schematic representation rather than a geographically accurate map.

\- Traffic data is manually entered or seeded rather than received from live physical sensors.

\- Scenario simulations use deterministic, rule-based estimates.

\- Login throttling is stored in memory and resets when Tomcat restarts.

\- Sessions are not shared across multiple Tomcat instances.



These limitations are documented to maintain transparency about the application's current capabilities.



\## 10. Conclusion



This traceability matrix connects UrbanSync's major requirements with their implementation, frontend components, database structure and available testing evidence.



It provides a reference for technical verification, project demonstration and Review 2 evaluation.



\---



\*\*Project Name:\*\* UrbanSync – Smart City Management System



\*\*Technology Stack:\*\* Java, Jakarta Servlets, JDBC, MySQL, Maven, HTML, CSS and JavaScript.



\*\*Documentation:\*\* Review 2 – Requirements Traceability Matrix
