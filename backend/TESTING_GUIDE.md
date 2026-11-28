# ResolveNow Backend Testing Guide

## Scope and safety

The existing Spring Boot, Spring Cloud, Java, service-port, database, Eureka,
Gateway, and production application configurations have not been changed for
this test setup. H2, the `test` profile, and test-only keys are under
`src/test`; H2 is a test-scoped dependency. Integration tests use an in-memory
database and mock Feign clients, so they do not access the development
PostgreSQL databases or require other microservices to be running.

The Maven test suites have **not** been run. This workspace has no configured
Java runtime, and the request was to prepare the tests for a later STS
demonstration. The tests below are prepared, not reported as passing.

## Coverage overview

| Module | Unit tests | Integration/context tests | HTTP contract tests | Total |
|---|---:|---:|---:|---:|
| Auth Service (`projectauthservice`) | 16 | 8 | 5 | 29 |
| Complaint Service (`projectcomplaintservice`) | 9 | 6 | 5 | 20 |
| Assignment Service (`projectassignmentservice`) | 11 | 5 | 4 | 20 |
| Notification Service (`projectnotificationservice`) | 7 | 5 | 4 | 16 |
| API Gateway (`projectapigateway`) | 5 | 4 | 0 | 9 |
| Eureka (`projecteurekaserver`, primary) | 0 | 2 | 0 | 2 |
| Eureka (`eurekaserverapp`, duplicate/legacy) | 0 | 2 | 0 | 2 |
| **Total prepared** | **48** | **32** | **18** | **98** |

The integration/context count includes the existing Spring application context
smoke tests. There are no disabled or skipped test methods.

## Test architecture

- **Unit tests** use JUnit 5 and Mockito to exercise service logic, controller
  authorization/status behavior, JWT validation, and downstream-call outcomes.
  The service under test is real; its repository or Feign dependencies are
  mocked where isolation is intended.
- **Database integration tests** use Spring Boot Test, MockMvc, and H2 with
  `@ActiveProfiles("test")`. They exercise controller, service, and repository
  together. Test data is cleared between methods. Evidence files are written
  only into JUnit temporary directories.
- **HTTP contract tests** are controller-level MockMvc tests in `contract`
  packages. They assert the actual route, method, headers/parameters,
  request/response JSON shape, and status codes. No Spring Cloud Contract
  generation plugin was added; these executable JUnit tests avoid a
  version-sensitive build plugin and need no external stub server.
- **Service-to-service tests** replace Feign clients with Mockito test doubles.
  They verify service calls and failure handling without requiring all
  microservices to run together.
- **Gateway tests** check existing `lb://` service IDs, JWT identity-header
  forwarding, rejection without a JWT, unknown routes, and the unavailable
  downstream response.
- **H2 and Docker:** no Docker or Testcontainers are required for these tests.
  The test profile disables Eureka discovery and uses an isolated in-memory
  database. Full-system demonstrations still require the services and their
  normal external dependencies.

### Main test classes

| Module | Test classes |
|---|---|
| Auth | `UserServiceImplTest`, `JwtUtilTest`, `AuthIntegrationTest`, `UserApiContractTest`, `ProjectauthserviceApplicationTests` |
| Complaint | `ComplaintServiceImplTest`, `ComplaintControllerTest`, `ComplaintIntegrationTest`, `ComplaintApiContractTest`, `ProjectcomplaintserviceApplicationTests` |
| Assignment | `AssignmentServiceImplTest`, `AssignmentControllerTest`, `AssignmentIntegrationTest`, `AssignmentApiContractTest`, `ProjectassignmentserviceApplicationTests` |
| Notification | `NotificationServiceImplTest`, `NotificationIntegrationTest`, `NotificationApiContractTest`, `ProjectnotificationserviceApplicationTests` |
| Gateway | `JwtGatewayFilterTest`, `GatewayIntegrationTest`, `ProjectapigatewayApplicationTests` |
| Eureka | `ProjecteurekaserverApplicationTests`; the duplicate module has `EurekaserverappApplicationTests` |

## Test dependencies

All modules already had `spring-boot-starter-test`. The Auth module already
had `spring-security-test`, and the Gateway already had `reactor-test`. Added
only `com.h2database:h2` with `test` scope to Auth, Complaint, Assignment, and
Notification. Versions remain managed by the existing Spring Boot 3.5.4 and
Spring Cloud 2025.0.0 configuration.

## Running from Spring Tool Suite

1. Use a Java 17 JDK in STS and import each service as an existing Maven
   project.
2. Select the affected projects and run **Maven > Update Project** after the
   H2 dependency changes.
3. In a module, open `src/test/java`, select an individual `*Test` class, and
   choose **Run As > JUnit Test**. The JPA integration tests activate the
   `test` profile themselves; no run configuration or production property
   changes are needed.
4. To run one module's full test suite later, right-click that module and
   choose **Run As > Maven test**. Do this one service at a time for the
   faculty demonstration.

## Maven commands for later

Run commands from the corresponding module directory. These commands are
provided for later use; they were not run as part of this preparation.

```powershell
# Auth
.\mvnw.cmd -Dtest=UserServiceImplTest,JwtUtilTest,UserApiContractTest,AuthIntegrationTest test

# Complaint
.\mvnw.cmd -Dtest=ComplaintServiceImplTest,ComplaintControllerTest,ComplaintApiContractTest,ComplaintIntegrationTest test

# Assignment
.\mvnw.cmd -Dtest=AssignmentServiceImplTest,AssignmentControllerTest,AssignmentApiContractTest,AssignmentIntegrationTest test

# Notification
.\mvnw.cmd -Dtest=NotificationServiceImplTest,NotificationApiContractTest,NotificationIntegrationTest test

# API Gateway
.\mvnw.cmd -Dtest=JwtGatewayFilterTest,GatewayIntegrationTest test

# Primary Eureka project
.\mvnw.cmd -Dtest=ProjecteurekaserverApplicationTests test

# Duplicate/legacy Eureka project
.\mvnw.cmd -Dtest=EurekaserverappApplicationTests test
```

To run every test in just one module later, use `.\mvnw.cmd test` from that
module. There is no root Maven aggregator POM in this workspace.

## Full-service demonstration sequence

The isolated tests do not need these processes. For a live demonstration,
start the existing services in this order:

1. Start **one** Eureka server on port 8761. Use `projecteurekaserver` as the
   primary project.
2. Start Auth (2029), Complaint (2026), Assignment (2027), and Notification
   (2028), with their normal local PostgreSQL databases available.
3. Start the API Gateway on port 8890.
4. Demonstrate the user complaint → admin assignment → staff progress and
   resolution → admin verification workflow through the existing frontend or
   Gateway Swagger UI. Verify the resulting database records and notifications.

`eurekaserverapp` is a second Eureka project in the workspace with the same
port and single-registry settings. Do not run both Eureka projects at once.
The configured service ID for both Assignment instances is
`projectassignmentservice`.

## Load-balancing demonstration

This is a manual live-system demonstration, not a result claimed by the
isolated test suite. It does not change application response bodies.

1. Start the Assignment application once on port 2027.
2. In STS, create a second Spring Boot run configuration for the same
   application class. Set program arguments to:

   ```text
   --server.port=2021 --eureka.instance.instance-id=projectassignmentservice:2021 --logging.level.org.springframework.cloud.loadbalancer.core=TRACE
   ```

3. Confirm that Eureka at `http://localhost:8761` lists two available
   `projectassignmentservice` instances (ports 2027 and 2021).
4. Send multiple authenticated requests to an existing `/assignments/**`
   Gateway route at port 8890. Use a test account/JWT; do not put a real token
   in source files or this guide.
5. Inspect the Gateway/LoadBalancer TRACE output and verify the selected
   instance address alternates between ports 2027 and 2021. Merely seeing both
   services start is not proof of load balancing.

## Expected results and limitations

- Unit and contract tests need only their module's test dependencies.
- Auth, Complaint, Assignment, and Notification integration tests use H2 and
  mocked downstream Feign clients; they do not test a live network call
  between services.
- `GatewayIntegrationTest` runs without Eureka instances and intentionally
  verifies the Gateway's failure response for an unavailable downstream
  service. It does not prove live service discovery or load balancing.
- Eureka context tests check the configured server identity and standalone
  registry settings; they do not register live clients.
- No test requires Docker. PostgreSQL-specific behavior beyond the current
  entity mappings is not covered by H2.
- Tests and dependencies are prepared but remain unverified until run with a
  configured Java 17 JDK from STS or Maven.
