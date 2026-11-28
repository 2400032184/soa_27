# ResolveNow backend

This folder contains the six active Spring Boot projects:

| Project folder | Service | Port |
|---|---|---:|
| `projectauthservice` | Auth Service | 2029 |
| `projectcomplaintservice` | Complaint Service | 2026 |
| `projectassignmentservice` | Assignment Service | 2027 |
| `projectnotificationservice` | Notification Service | 2028 |
| `projectapigateway` | API Gateway | 8890 |
| `projecteurekaserver` | Eureka Server | 8761 |

The second Assignment instance uses the same service project and can be started
on port 2021. `eurekaserverapp` is a duplicate Eureka project elsewhere in the
STS workspace and is not included here; run only one Eureka server.

## Local configuration

Sensitive values are intentionally not stored in this repository. Before
starting the services, configure these environment variables locally:

- `DB_PASSWORD` — password for the local PostgreSQL databases used by Auth,
  Complaint, Assignment, and Notification.
- `JWT_SECRET` — a strong key of at least 32 bytes, set to the same value for
  Auth and the API Gateway.
- `APP_ADMIN_SETUP_KEY` — optional first-admin setup key consumed by Auth.

The production property files reference these variables. Test-only values are
in each module's `src/test/resources/application-test.properties`; they do not
change normal application startup.

## Testing

See [TESTING_GUIDE.md](./TESTING_GUIDE.md) for the module test coverage, STS
instructions, Maven commands, full-service demonstration, and two-instance
Assignment load-balancing procedure.
