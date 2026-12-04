# \# UrbanSync – Testing Documentation

#

# \## 1. Introduction

#

# This document describes the testing strategy, automated test coverage, integration testing approach and manual verification procedures for the UrbanSync Smart City Management System.

#

# Testing is performed to verify application functionality, security controls, business rules, database operations and application reliability.

#

# \## 2. Testing Environment

#

# | Component | Technology |

# |---|---|

# | Programming Language | Java |

# | Testing Framework | JUnit |

# | Build Tool | Maven |

# | Database | MySQL |

# | Database Connectivity | JDBC |

# | Web Technology | Jakarta Servlets |

# | Application Server | Apache Tomcat |

# | Frontend | HTML, CSS, JavaScript |

#

# \## 3. Automated Testing Commands

#

# \### Unit Tests

#

# ```bash

# mvn clean test

# ```

#

# \### Application Packaging

#

# ```bash

# mvn clean package

# ```

#

# \### MySQL Integration Tests

#

# ```bash

# mvn clean verify -Pintegration

# ```

#

# MySQL integration tests require a dedicated test database. Refer to the database setup instructions before execution.

#

# Test reports:

#

# \- Unit test reports: `target/surefire-reports/`

# \- Integration test reports: `target/failsafe-reports/`

#

# \## 4. Unit Testing Coverage

#

# The automated test suite covers the following application areas:

#

# | Testing Area | Test Classes | Coverage |

# |---|---|---|

# | Password Security | PasswordHasherTest | Password hashing, verification and malformed hash handling |

# | Role-Based Access | AccessPolicyTest, PageAccessRulesTest | User roles and permission validation |

# | Login Protection | LoginAttemptTrackerTest | Login attempts, lockout and expiry |

# | Security Tokens | SecurityTokensTest | Token generation and validation |

# | Incident Management | IncidentTriageTest, IncidentRulesTest | Incident prioritisation and validation |

# | Resource Assignment | AssignmentRulesTest | Resource assignment and status validation |

# | Complaint Management | ComplaintAccessTest | Complaint ownership and access restrictions |

# | Report Authorization | ReportAuthorizationTest | Report access permissions |

# | Settings | SettingsValidationTest | Settings validation |

# | Database Transactions | TransactionManagerTest | Commit, rollback and connection handling |

# | JDBC | JdbcTest, EntityDaoTest | Database operations and SQL parameter handling |

# | JSON Processing | JsonTest | JSON serialization and validation |

# | Input Validation | InputTest | Input validation and error handling |

# | CSV Export | CsvWriterTest | CSV generation and formula-injection protection |

# | Analytics | CityHealthCalculatorTest, ReadinessCalculatorTest | City health and resource readiness calculations |

# | Domain Rules | StatusRulesTest | Incident, complaint and traffic status rules |

# | Simulation | ScenarioSimulatorsTest | Six simulation scenarios |

# | Snapshot Integrity | SnapshotImmutabilityTest | Data immutability |

# | Concurrency | SweepRunnerTest | Concurrent execution and failure handling |

# | Security Filters | SecurityFiltersTest | Authentication, authorization and CSRF |

# | Servlet Integration | ApiServletIntegrationTest, RouteTest | Servlet routing and HTTP responses |

# | Configuration | AppConfigTest | Application configuration validation |

# | Database Test Protection | MySqlTestDatabaseGuardTest | Test database safety checks |

#

# \## 5. MySQL Integration Testing

#

# The project includes dedicated MySQL integration test classes.

#

# | Integration Test | Testing Objective |

# |---|---|

# | IncidentWorkflowIT | Incident creation, resource assignment and resolution |

# | TransactionRollbackIT | Database rollback and constraints |

# | ComplaintOwnershipIT | Resident complaint ownership restrictions |

# | SimulationNoMutationIT | Operational data integrity during simulations |

# | AuthAndDashboardIT | Authentication and dashboard database operations |

#

# These tests require a dedicated test database.

#

# \### Test Database Configuration

#

# ```sql

# CREATE DATABASE urbansync\_test CHARACTER SET utf8mb4;

# ```

#

# Configure the following environment variables in Windows CMD:

#

# ```cmd

# set "URBANSYNC\_TEST\_DB\_URL=jdbc:mysql://localhost:3306/urbansync\_test"

# set "URBANSYNC\_TEST\_DB\_USER=root"

# set "URBANSYNC\_TEST\_DB\_PASSWORD=your-password"

# ```

#

# Execute the integration tests:

#

# ```cmd

# mvn clean verify -Pintegration

# ```

#

# \*\*Important:\*\* MySQL integration test execution must be verified separately. The successful unit-test build does not establish that these tests have passed.

#

# \## 6. Manual Testing Checklist

#

# The following application workflows should be verified after deployment.

#

# | Test ID | Module | Test Scenario | Expected Result | Status |

# |---|---|---|---|---|

# | MT-01 | Admin Dashboard | Open the dashboard | Dashboard loads successfully | Pending manual verification |

# | MT-02 | Incident Management | Create a new incident | Incident is created successfully | Pending manual verification |

# | MT-03 | Resource Management | Assign a suggested resource | Resource assignment is reflected | Pending manual verification |

# | MT-04 | Resource Management | Attempt duplicate assignment | Duplicate assignment is rejected | Pending manual verification |

# | MT-05 | Traffic Management | Close a road with a reason | Road status changes and alert is generated | Pending manual verification |

# | MT-06 | Traffic Management | Reopen a closed road | Road status is updated and alert deactivated | Pending manual verification |

# | MT-07 | Simulation | Run a Road Closure scenario | Simulation results are displayed | Pending manual verification |

# | MT-08 | Simulation | Run a Heavy Rain sweep | Sweep results are generated | Pending manual verification |

# | MT-09 | Resident Complaints | Submit a complaint | Complaint is recorded | Pending manual verification |

# | MT-10 | Complaint Security | Access another resident's complaint | Unauthorized access is prevented | Pending manual verification |

# | MT-11 | Role Security | Resident accesses an admin page | Access is denied | Pending manual verification |

# | MT-12 | Session Security | Sign out and press browser back | Protected pages remain inaccessible | Pending manual verification |

#

# Manual test results must be updated after actual execution.

#

# \## 7. Verified Automated Test Results

#

# The following results were obtained from the local Windows CMD environment on 05 December 2026.

#

# | Metric | Result |

# |---|---:|

# | Test Classes | 28 |

# | Total Tests Executed | 154 |

# | Failures | 0 |

# | Errors | 0 |

# | Skipped | 0 |

# | Test Execution | SUCCESS |

#

# \### Maven Build Verification

#

# | Verification | Result |

# |---|---|

# | `mvn clean test` | BUILD SUCCESS |

# | `mvn clean package` | BUILD SUCCESS |

# | WAR Packaging | SUCCESS |

#

# \### Generated WAR File

#

# File Name: `urbansync.war`

#

# Location:

#

# `target/urbansync.war`

#

# File Size:

#

# `12,328,688 bytes`

#

# The WAR file was successfully generated and verified using Windows CMD.

#

# \## 8. Testing Limitations

#

# \- Automated unit tests verify the tested business rules and application components.

# \- MySQL integration tests require separate execution against a dedicated database.

# \- Manual application workflows require separate execution and recording.

# \- Automated test results do not guarantee that every possible application workflow is defect-free.

# \- Security testing documented here does not represent a formal penetration test.

#

# \## 9. Conclusion

#

# UrbanSync successfully completed its local automated Maven testing and WAR packaging process.

#

# A total of 154 automated tests were executed with zero failures, zero errors and zero skipped tests.

#

# The application was also successfully packaged into a deployable WAR file.

#

# The documented test strategy covers business logic, security, database operations, validation, concurrency, analytics and simulation functionality.

#

# \---

#

# \*\*Project:\*\* UrbanSync – Smart City Management System

#

# \*\*Testing Documentation:\*\* Review 2

#

# \*\*Technology:\*\* Java, JUnit, Maven, MySQL, JDBC and Jakarta Servlets
