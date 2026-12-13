# Multi-Tenant Expense & Subscription Tracker API

[![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Flyway](https://img.shields.io/badge/Flyway-Migrations-CC0200?logo=flyway&logoColor=white)](https://flywaydb.org/)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)
[![OpenAPI](https://img.shields.io/badge/OpenAPI-3.0%20Swagger-85EA2D?logo=swagger&logoColor=black)](https://springdoc.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)

A production-ready, multi-tenant REST API for tracking personal or team expenses, monthly category budgets, and recurring subscriptions with automated renewal alerts. Built with **Java 17**, **Spring Boot 3**, **PostgreSQL**, **Flyway**, **Stateless JWT Authentication**, and **Docker**.

---

## Key Features

- **Strict Multi-Tenant Data Isolation:** Every domain entity (`categories`, `expenses`, `budgets`, `subscriptions`, `notifications`) is scoped by `user_id` derived from the verified JWT principal. Cross-tenant lookups return `404 Not Found` so resource existence is never leaked.
- **Stateless JWT Auth & BCrypt:** `POST /api/v1/auth/register` and `POST /api/v1/auth/login` issue HMAC-SHA signed JWTs (`jjwt`) with BCrypt password hashing and automatic seeding of 8 default expense categories on registration.
- **Expenses & Filtering:** Full CRUD with dynamic JPA Specifications filtering by date range (`from`, `to`), `categoryId`, sorting, and pagination (`Pageable`).
- **Monthly Budgets & Summary Analytics:** Set per-category monthly limits and query `GET /api/v1/budgets/summary?month=yyyy-MM` for total budget, total spent, remaining budget, percentage used, and per-category over-budget flags.
- **Recurring Subscriptions & Daily Renewal Alerts:** Track `MONTHLY` and `YEARLY` subscriptions. A `@Scheduled` daily job automatically rolls forward overdue billing dates and creates idempotent renewal alerts in `notifications` for active subscriptions due within the next 3 days.
- **Standardized Error Handling:** `@RestControllerAdvice` global exception handler returning consistent JSON payloads for HTTP `400`, `401`, `403`, `404`, `405`, `409`, and `500`.
- **Interactive API Docs & Observability:** SpringDoc OpenAPI / Swagger UI at `/swagger-ui.html` and Spring Boot Actuator health probes at `/actuator/health`.
- **Built-in Web UI (HTML5 / CSS3 / Vanilla JS):** Responsive single-page dashboard served at `/` (`src/main/resources/static/`) for sign-up/login, budget progress bars, expense filtering, S3 receipt uploads, subscription management, categories, and renewal alerts.
- **Amazon S3 Receipt Storage (AWS SDK v2):** Attach, download, and delete expense receipts (JPEG, PNG, WebP, PDF up to 5 MB) stored under tenant-scoped S3 keys (`users/{userId}/expenses/{expenseId}/...`), with LocalStack S3 included in `docker-compose.yml` for local development.

---

## Architecture

```mermaid
flowchart LR
    Client["Client / Swagger UI"] -->|HTTP + Bearer JWT| Security["Spring Security Filter Chain\n(JwtAuthenticationFilter)"]
    Security --> Controllers["REST Controllers\n/api/v1/*"]
    Controllers --> Services["Service Layer\n(Tenant-Scoped via CurrentUserProvider)"]
    Scheduler["SubscriptionRenewalScheduler\n(@Scheduled Daily)"] --> AlertService["SubscriptionAlertService"]
    AlertService --> Repos
    Services --> Repos["Spring Data JPA Repositories"]
    Repos --> DB[("PostgreSQL 16\nManaged by Flyway")]
    Controllers -.->|Exceptions| Advice["GlobalExceptionHandler\n(@RestControllerAdvice)"]
```

### Package Structure

```text
src/main/java/com/expensetracker/
├── config/       # Typed configuration properties, Clock, Scheduling & OpenAPI config
├── controller/   # REST controllers (Auth, Category, Expense, Budget, Subscription, Notification, Admin)
├── dto/          # Immutable Java record request/response DTOs & PageResponse
├── entity/       # JPA entities (User, Category, Expense, Budget, Subscription, Notification)
├── exception/    # GlobalExceptionHandler & standardized ErrorResponse
├── repository/   # Tenant-scoped Spring Data JPA repositories & ExpenseSpecifications
├── scheduler/    # SubscriptionRenewalScheduler (@Scheduled daily renewal check)
├── security/     # JwtService, JwtAuthenticationFilter, SecurityConfig, CurrentUserProvider
└── service/      # Business logic (Auth, Category, Expense, Budget, Subscription, Notification, Alerts)
```

---

## Quickstart with Docker Compose

### 1. Clone and configure environment

```bash
git clone https://github.com/<your-username>/multi-tenant-expense-tracker-api.git
cd multi-tenant-expense-tracker-api
cp .env.example .env
```

> **Security note:** Before deploying to any shared or production environment, generate a strong Base64-encoded 256-bit+ secret for `JWT_SECRET`:
> ```bash
> openssl rand -base64 48
> ```

### 2. Start PostgreSQL and the API

```bash
docker-compose up --build
```

The API and Web UI start on **`http://localhost:8080`** once PostgreSQL passes its health check and Flyway applies `V1__init_schema.sql`.

- **Web UI:** Open **[http://localhost:8080/](http://localhost:8080/)** to register, log in, and manage budgets, expenses, subscriptions, categories, and renewal alerts.

### 3. Access Swagger UI

Open **[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)** in your browser:

1. Call **`POST /api/v1/auth/register`** with your name, email, and password (min 8 chars).
2. Copy the `accessToken` from the response.
3. Click the **Authorize** button in the top-right of Swagger UI and paste the token.
4. All protected endpoints are now ready to test interactively.

---

## Local Development & Testing (Without Docker)

### Prerequisites
- Java 17+
- Maven 3.9+ (or use the included `./mvnw` wrapper)
- PostgreSQL 16 (for running the app locally; tests use H2 in PostgreSQL compatibility mode)

### Run Unit & Integration Tests

```bash
./mvnw test
```

The test suite covers:
- JWT signing, verification, expiry, and tampering (`JwtServiceTest`)
- Registration, login, BCrypt hashing, and duplicate email handling (`AuthServiceTest`, `AuthIntegrationTest`)
- Multi-tenant isolation across expenses, categories, budgets, and subscriptions (`TenantIsolationIntegrationTest`)
- Expense filtering, pagination, and monthly budget summary calculations (`BudgetServiceTest`, `ExpenseAndBudgetIntegrationTest`)
- Subscription renewal scheduler, billing-date rollovers, and notification idempotency (`SubscriptionAlertServiceTest`, `SubscriptionRenewalSchedulerTest`, `SubscriptionRenewalIntegrationTest`)

---

## API Endpoint Summary

All endpoints except `/api/v1/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**`, and `/actuator/health` require an `Authorization: Bearer <token>` header.

| Domain | Method | Endpoint | Description |
| :--- | :--- | :--- | :--- |
| **Auth** | `POST` | `/api/v1/auth/register` | Register account, seed 8 default categories, return JWT |
| **Auth** | `POST` | `/api/v1/auth/login` | Authenticate with email/password, return JWT |
| **Categories** | `GET` | `/api/v1/categories` | List all categories for the authenticated user |
| **Categories** | `GET` | `/api/v1/categories/{id}` | Get a single category |
| **Categories** | `POST` | `/api/v1/categories` | Create a custom category |
| **Categories** | `PUT` | `/api/v1/categories/{id}` | Update a category |
| **Categories** | `DELETE` | `/api/v1/categories/{id}` | Delete a category (returns `409` if referenced by expenses) |
| **Expenses** | `GET` | `/api/v1/expenses` | Search expenses (`from`, `to`, `categoryId`, `page`, `size`, `sort`) |
| **Expenses** | `GET` | `/api/v1/expenses/{id}` | Get a single expense |
| **Expenses** | `POST` | `/api/v1/expenses` | Create an expense |
| **Expenses** | `PUT` | `/api/v1/expenses/{id}` | Update an expense |
| **Expenses** | `DELETE` | `/api/v1/expenses/{id}` | Delete an expense (and its S3 receipt if present) |
| **Expenses (S3)** | `POST` | `/api/v1/expenses/{id}/receipt` | Upload or replace an expense receipt in Amazon S3 |
| **Expenses (S3)** | `GET` | `/api/v1/expenses/{id}/receipt` | Download an expense receipt from Amazon S3 |
| **Expenses (S3)** | `DELETE` | `/api/v1/expenses/{id}/receipt` | Delete an expense receipt from Amazon S3 |
| **Budgets** | `GET` | `/api/v1/budgets` | List budgets (optional `?month=yyyy-MM`) |
| **Budgets** | `GET` | `/api/v1/budgets/summary` | Monthly summary: total spent, remaining & `%` used (`?month=yyyy-MM`) |
| **Budgets** | `GET` | `/api/v1/budgets/{id}` | Get a single budget |
| **Budgets** | `POST` | `/api/v1/budgets` | Create a monthly category budget |
| **Budgets** | `PUT` | `/api/v1/budgets/{id}` | Update a budget |
| **Budgets** | `DELETE` | `/api/v1/budgets/{id}` | Delete a budget |
| **Subscriptions** | `GET` | `/api/v1/subscriptions` | List subscriptions (paginated, optional `?active=true\|false`) |
| **Subscriptions** | `GET` | `/api/v1/subscriptions/{id}` | Get a single subscription |
| **Subscriptions** | `POST` | `/api/v1/subscriptions` | Create a recurring subscription (`MONTHLY` / `YEARLY`) |
| **Subscriptions** | `PUT` | `/api/v1/subscriptions/{id}` | Update a subscription |
| **Subscriptions** | `DELETE` | `/api/v1/subscriptions/{id}` | Delete a subscription |
| **Notifications** | `GET` | `/api/v1/notifications` | List upcoming renewal alerts (paginated, optional `?unreadOnly=true`) |
| **Notifications** | `GET` | `/api/v1/notifications/unread-count` | Count unread alerts |
| **Notifications** | `PATCH` | `/api/v1/notifications/{id}/read` | Mark one notification as read |
| **Notifications** | `PATCH` | `/api/v1/notifications/read-all` | Mark all notifications as read |
| **Admin** | `POST` | `/api/v1/admin/jobs/renewal-check` | Trigger renewal check immediately (`ROLE_ADMIN` only) |
| **Actuator** | `GET` | `/actuator/health` | Liveness & readiness health probe |

---

## Environment Variables

See [`.env.example`](.env.example) for all supported variables:

| Variable | Default | Description |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8080` | HTTP server port |
| `DB_URL` | `jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}` | Full JDBC URL override |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `5432` / `expense_tracker` | PostgreSQL connection parts |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | PostgreSQL credentials |
| `JWT_SECRET` | *(dev default)* | **Required in prod:** Base64-encoded HMAC-SHA secret (≥ 256 bits) |
| `JWT_EXPIRATION_MS` | `86400000` (24h) | JWT validity window in milliseconds |
| `SCHEDULER_ENABLED` | `true` | Enable/disable the daily renewal scheduler |
| `RENEWAL_CRON` | `0 0 8 * * *` | Spring cron expression for daily renewal checks |
| `ALERT_DAYS_AHEAD` | `3` | Days ahead of `nextBillingDate` to emit renewal alerts |
| `APP_TIMEZONE` | `UTC` | Timezone used by the application clock and scheduler |
| `AWS_S3_ENABLED` | `false` (`true` in Compose) | Enable Amazon S3 receipt storage (`software.amazon.awssdk:s3`) |
| `AWS_S3_BUCKET` | `expense-tracker-receipts` | Target S3 bucket name |
| `AWS_REGION` | `us-east-1` | AWS region for S3 |
| `AWS_S3_ENDPOINT` | *(empty)* | Optional custom endpoint (e.g., `http://localstack:4566` for LocalStack) |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` | *(empty)* | Static credentials (optional when using AWS IAM roles) |
| `AWS_S3_PATH_STYLE` | `false` (`true` in Compose) | Enable path-style S3 addressing for LocalStack |

---

## Cloud Deployment Guide

### Option 1: Railway
1. Create a new Railway project and add a **PostgreSQL** service.
2. Add a new service from this GitHub repository — Railway automatically detects the `Dockerfile`.
3. Configure environment variables on the API service:
   - `DB_HOST=${{Postgres.PGHOST}}`
   - `DB_PORT=${{Postgres.PGPORT}}`
   - `DB_NAME=${{Postgres.PGDATABASE}}`
   - `DB_USERNAME=${{Postgres.PGUSER}}`
   - `DB_PASSWORD=${{Postgres.PGPASSWORD}}`
   - `JWT_SECRET=<output of openssl rand -base64 48>`
   - `SERVER_PORT=8080`
4. Generate a public domain in Railway Settings and verify `/actuator/health`.

### Option 2: Render
1. Provision a **PostgreSQL** database on Render and copy its internal connection details.
2. Create a new **Web Service** linked to this repository with Runtime set to **Docker**.
3. Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, and a strong `JWT_SECRET` in **Environment**.
4. Set the Health Check Path to `/actuator/health` and deploy.

### Option 3: AWS EC2 (Docker Compose)
1. Launch an Ubuntu 24.04 EC2 instance (`t3.small` or larger) with inbound rules for ports `22`, `80`, and `443` (and `8080` if not fronting with Nginx/Caddy).
2. Install Docker & Docker Compose:
   ```bash
   curl -fsSL https://get.docker.com | sh
   sudo usermod -aG docker $USER
   ```
3. Clone the repo, create `.env` with strong `DB_PASSWORD` and `JWT_SECRET`, and run:
   ```bash
   docker compose up -d --build
   ```
4. Place **Caddy** or **Nginx + Certbot** in front of `localhost:8080` for automatic HTTPS.

---

## CI/CD

GitHub Actions (`.github/workflows/ci.yml`) runs automatically on every push and pull request to `main`:
1. **`test` job:** Sets up JDK 17 (Temurin), caches Maven dependencies, runs `mvn -B test`, and packages the JAR.
2. **`docker` job:** Builds the multi-stage `Dockerfile` using Buildx to verify container packaging.
