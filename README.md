# hrms-platform

Multi-tenant Core HR portal: attendance, leave, KRAs, self-service, and later an AI assistant.
One repository for everything.

```
hrms-platform/
├── backend/             Spring Boot 3.5, Java 21 (modular monolith)
├── web/                 React + TypeScript (not started)
├── mobile/              React Native / Expo (not started)
├── docker/              init script for the local database
├── docker-compose.yml   PostgreSQL 16 + Redis for local development
└── docs/                design notes; start with docs/sprint-0.md
```

## Run it locally

You need JDK 21 (or newer) and Docker Desktop running.

```powershell
docker compose up -d            # from the repo root: starts PostgreSQL and Redis
cd backend
.\mvnw spring-boot:run          # Windows  (macOS/Linux: ./mvnw spring-boot:run)
```

The first run downloads all libraries, so it takes a few minutes. Then:

- Health: http://localhost:8080/actuator/health
- API docs (Swagger UI): http://localhost:8080/swagger-ui.html

Log in as a demo user (password `Demo@12345` for all of them):

| Company code | Email              | Roles              |
|--------------|--------------------|--------------------|
| acme         | asha@acme.test     | EMPLOYEE, HR_ADMIN |
| acme         | vikram@acme.test   | EMPLOYEE           |
| globex       | rahul@globex.test  | EMPLOYEE, HR_ADMIN |

## Run the tests

```powershell
cd backend
.\mvnw test
```

Docker must be running: the tests start their own throwaway PostgreSQL.
