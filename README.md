# LeadSphere

[![CI/CD](https://github.com/vivek9589/Project-_LeadSphere/actions/workflows/main.yml/badge.svg)](https://github.com/vivek9589/Project-_LeadSphere/actions/workflows/main.yml)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2024.x%20%7C%202025.x-6DB33F)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Status](https://img.shields.io/badge/status-active%20development-brightgreen)

LeadSphere is a microservices-based lead management, sales-user administration, and
sales-analytics platform built with Java 21 and Spring Boot. It provides a complete
backend for capturing and qualifying leads, assigning ownership, managing sales teams,
tracking targets, and serving role-aware dashboards to admins and sales users.

The platform uses service discovery (Netflix Eureka), an API gateway, stateless JWT
authentication, OpenFeign for service-to-service communication, and MySQL for
persistence. The entire stack can be built and shipped with Docker and GitHub Actions.

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Services](#services)
- [Technology Stack](#technology-stack)
- [Repository Structure](#repository-structure)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [Quick Start with Docker Compose](#quick-start-with-docker-compose)
  - [Running Services Locally](#running-services-locally)
- [Configuration](#configuration)
- [Authentication and Authorization](#authentication-and-authorization)
- [API Reference](#api-reference)
- [Data Model](#data-model)
- [Testing](#testing)
- [CI/CD and Deployment](#cicd-and-deployment)
- [Security](#security)
- [Troubleshooting](#troubleshooting)
- [Contributing](#contributing)
- [Roadmap](#roadmap)
- [License](#license)
- [Contact](#contact)

---

## Overview

LeadSphere is organized as a set of independently deployable Spring Boot services behind
a single edge gateway:

- Clients authenticate once against the **JWT Auth Service** and receive a signed token.
- The **API Gateway** routes requests to the correct downstream service.
- Each downstream service validates the JWT independently and enforces role-based access.
- Services collaborate through **OpenFeign** using service discovery, forwarding the
  caller's bearer token for downstream authorization.
- The **Analytics Service** acts as a read-side aggregator over data exposed by the
  **Lead Service**.
- **MySQL** stores users, leads, lead sources, and sales targets.

The codebase is suitable for local development, containerized deployment, and automated
multi-architecture image publishing through GitHub Actions.

> **Note:** The CI/CD workflow and production Compose file still use the legacy project
> name **Inventotrack**. These references are preserved for the existing deployment
> pipeline and can be renamed when the infrastructure is migrated.

---

## Features

### Lead Management
- Create, read, update, and delete leads with validation and duplicate detection
  (email + company).
- Lead lifecycle tracking: `NEW`, `QUALIFIED`, `PROPOSITION`, `WON`, `REJECTED`.
- Automatic close-date capture when a lead transitions to `WON`.
- Owner assignment and owner-scoped access for sales users.
- Global search across contact name, email, company, and opportunity.
- Owner filter list and dashboard metrics (counts by status, source, and owner).
- Dynamic lead-source management with suggestions and duplicate normalization.
- Monthly sales-target management per user.

### User and Team Management
- Sales-user CRUD with `ADMIN`-only operations.
- Role and permission model (`ADMIN`, `SALES_USER`, `LEAD`).
- Invitation workflow with generated temporary passwords and email delivery.
- Active-user directory and activation counts for assignment pickers.
- Profile-picture upload and retrieval backed by Cloudinary.
- Forgot-password notification flow.

### Authentication
- Stateless login with Spring Security's delegating password encoder. The current user
  service stores `{noop}` values; migrating to BCrypt or Argon2 is recommended (see
  [Security](#security)).
- HS256 JWT issuance with user ID, email, and authorities claims.
- Token forwarding between services through Feign interceptors.
- Public auth endpoints for login and password-reset initiation.
- OpenAPI/Swagger UI available on the auth service.

### Analytics
- Admin dashboard with optional owner filter.
- Sales-user dashboard automatically scoped to the authenticated user's ID.
- Date ranges: `today`, `this_week`, `this_month`, `this_year`, `total`.
- Aggregated sales performance, pipeline, and monthly/quarterly attainment.

### Platform
- Eureka-based service discovery.
- Spring Cloud Gateway (MVC) with load-balanced routes and CORS.
- Environment-specific profiles: `dev`, `staging` (placeholder), `prod`.
- Actuator health endpoints for every service.
- Container images run as non-root with container-aware memory limits.
- Multi-architecture Docker builds (`amd64` + `arm64`) in CI.

---

## Architecture

```mermaid
flowchart TB
    Client["Web / Mobile Client"]

    subgraph Edge["Edge Layer"]
        GW["API Gateway<br/>:8080"]
    end

    subgraph Services["Business Services"]
        AUTH["jwt-auth-service<br/>:8084"]
        USER["user-service<br/>:8081"]
        LEAD["lead-service<br/>:8082"]
        ANA["analytics-service<br/>:8085"]
    end

    subgraph Platform["Platform"]
        EUR["Eureka Server<br/>:8761"]
        DB[("MySQL 8<br/>:3306")]
    end

    Client -->|"REST + Bearer JWT"| GW
    GW --> AUTH
    GW --> USER
    GW --> LEAD
    GW --> ANA

    AUTH -.->|"Feign: user lookup<br/>password reset email"| USER
    USER -.->|"Feign: sales targets"| LEAD
    LEAD -.->|"Feign: user details"| USER
    ANA -.->|"Feign: dashboard data"| LEAD

    GW -.->|"discovery"| EUR
    AUTH -.-> EUR
    USER -.-> EUR
    LEAD -.-> EUR
    ANA -.-> EUR

    AUTH --> DB
    USER --> DB
    LEAD --> DB
```

**Request flow**

1. A client calls the gateway (for example `POST /api/auth/login`).
2. The gateway resolves the target service through Eureka and forwards the request.
3. The auth service loads the user through Feign, verifies the password, and signs a JWT.
4. The client sends `Authorization: Bearer <token>` on subsequent calls.
5. Every downstream service validates the token signature and expiry locally.
6. Method-level security (`@PreAuthorize`) enforces role and permission checks.
7. Feign interceptors propagate the bearer token on internal calls.

---

## Services

| Service | Port | Responsibility | Key Dependencies |
|---|---:|---|---|
| `eureka-server` | `8761` | Service registry and discovery dashboard | Spring Cloud Netflix Eureka Server |
| `gateway` | `8080` | Single entry point, routing, CORS, load balancing | Gateway MVC, Eureka Client, LoadBalancer, Security |
| `jwt-auth-service` | `8084` | Login, JWT issuance, forgot-password initiation, OpenAPI | Spring Security, JJWT, OpenFeign, MySQL, Springdoc |
| `user-service` | `8081` | Sales-user management, invitations, notifications, avatars, targets proxy | JPA, Security, OpenFeign, Mail, Thymeleaf, Cloudinary |
| `lead-service` | `8082` | Lead lifecycle, sources, ownership, search, targets, dashboards | JPA, Security, OpenFeign, ModelMapper, MySQL |
| `analytics-service` | `8085` | Admin and sales-user dashboard aggregation | Security, OpenFeign, Eureka Client |
| `MySQL` | `3306` | Shared relational datastore | MySQL 8.0 |

**Gateway route mapping**

| Public path | Target service |
|---|---|
| `/api/auth/**` | `jwt-auth-service` |
| `/sales-user/**` | `user-service` |
| `/lead/**` | `lead-service` |
| `/analytics/**` | `analytics-service` |

Routes are defined programmatically in
`gateway/src/main/java/.../config/GatewayConfig.java` and supplemented by
`gateway/src/main/resources/application.yml`.

---

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.4.1 (`lead-service`), 3.5.9 (other runtime services), 4.0.0 (scaffold parent) |
| Cloud | Spring Cloud 2024.0.0 / 2025.0.1 |
| Discovery | Netflix Eureka |
| Gateway | Spring Cloud Gateway Server Web MVC |
| Security | Spring Security, OAuth2 Resource Server, JJWT 0.12.6 |
| Persistence | Spring Data JPA, Hibernate, MySQL 8 |
| Service Calls | OpenFeign, Spring Cloud LoadBalancer |
| Mapping | ModelMapper 3.2.0 |
| Boilerplate | Lombok |
| Mail | Spring Boot Mail, Thymeleaf templates |
| Media | Cloudinary |
| Documentation | Springdoc OpenAPI (auth service), Actuator |
| Build | Maven |
| Containers | Docker, Docker Compose |
| CI/CD | GitHub Actions, Docker Buildx, Docker Hub, SSH deployment |
| Utilities | Virtual threads (enabled through `spring.threads.virtual.enabled`) |

---

## Repository Structure

```text
Project-_LeadSphere/
├── .github/
│   └── workflows/
│       └── main.yml              # Build, push, and deploy pipeline
├── analytics-service/            # Dashboard aggregation service
├── eureka-server/                # Service discovery server
├── gateway/                      # API gateway and route configuration
├── jwt-auth-service/             # Authentication and JWT issuance
├── lead-service/                 # Lead, source, target, and dashboard APIs
├── user-service/                 # Sales-user, invite, mail, and avatar APIs
├── leadsphere-parent/            # Parent/scaffold POM (not used as a reactor)
├── docker-compose.yml            # Local full-stack environment
├── docker-compose.prod.yml       # Production Compose definition
└── README.md
```

Each service is an **independent Maven project**. There is currently no root reactor
POM, so services must be built individually (as the CI pipeline does).

---

## Getting Started

### Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 21+ | Required by all services |
| Maven | 3.9+ | No Maven wrapper is committed |
| Docker Desktop | Latest | Includes Docker Compose v2 |
| MySQL | 8.0 | Only needed for non-Docker development |
| Git | Latest | |

Optional for full functionality:

- SMTP credentials for invitation and password-reset emails.
- Cloudinary account for profile-image uploads.

### Quick Start with Docker Compose

The Dockerfiles copy pre-built JARs from each module's `target/` directory. Build the
artifacts **before** starting Compose.

**1. Clone the repository**

```bash
git clone https://github.com/vivek9589/Project-_LeadSphere.git
cd Project-_LeadSphere
```

**2. Build all service JARs**

Bash:

```bash
for service in eureka-server gateway jwt-auth-service user-service lead-service analytics-service; do
  (cd "$service" && mvn clean package -DskipTests)
done
```

PowerShell:

```powershell
"eureka-server","gateway","jwt-auth-service","user-service","lead-service","analytics-service" |
  ForEach-Object {
    Push-Location $_
    mvn clean package -DskipTests
    Pop-Location
  }
```

**3. Start the full stack**

```bash
docker compose up --build -d
```

**4. Verify**

```bash
docker compose ps
docker compose logs -f gateway
```

| Endpoint | URL |
|---|---|
| Eureka dashboard | <http://localhost:8761> |
| API gateway | <http://localhost:8080> |
| Auth health | <http://localhost:8084/actuator/health> |
| Auth Swagger UI | <http://localhost:8084/swagger-ui.html> |
| User service health | <http://localhost:8081/actuator/health> |
| Lead service health | <http://localhost:8082/actuator/health> |
| Analytics health | <http://localhost:8085/actuator/health> |

**Stop the stack**

```bash
docker compose down          # keep the database volume
docker compose down -v       # remove the database volume and all data
```

The local Compose stack creates the `usersdb` schema automatically with development
credentials. **Do not reuse these credentials outside local development.**

### Running Services Locally

Use this option when developing or debugging a single service.

**1. Start MySQL and create the schema**

```sql
CREATE DATABASE usersdb;
```

The default local configuration expects:

```text
Host:     localhost:3306
Database: usersdb
Username: root
Password: password
```

Override these with `DB_HOST` and standard Spring datasource environment variables if
your local setup differs.

**2. Start the services in this order** (each in a separate terminal):

```bash
cd eureka-server      && mvn spring-boot:run
cd gateway            && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd jwt-auth-service   && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd user-service       && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd lead-service       && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd analytics-service  && mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Eureka should show all registered services within roughly 30 seconds. The gateway is
ready when `http://localhost:8080/actuator/health` reports `UP`.

**3. Log in with the seeded dev admin**

There is no public signup endpoint; `user-service` seeds one `ADMIN` account when the
`dev` (or default) profile starts and no user with that email exists:

```text
Email:    admin@example.com
Password: admin123
```

Override with `DEV_ADMIN_EMAIL` and `DEV_ADMIN_PASSWORD` if needed. Log in at the
frontend using `http://localhost:8080/api/auth/login`, then create additional users via
`POST /sales-user/create` or `POST /sales-user/invite` with the admin's bearer token.

If you already have a `usersdb` from before this seeder existed, insert the first admin
manually instead (the auth service uses `{noop}` passwords in local dev):

```sql
INSERT INTO `user` (first_name, last_name, email, password, role, is_active)
VALUES ('System', 'Admin', 'admin@example.com', '{noop}admin123', 'ADMIN', 1);
```

**4. Configure optional integrations**

Invitations and password-reset emails require SMTP settings. Avatar uploads require
Cloudinary credentials. Without them, the rest of the application still runs, but those
specific endpoints will fail.

---

## Configuration

Spring profiles are stored per service as `application.properties`,
`application-{profile}.properties`, or `application.yml`.

| Profile | Purpose | Typical Use |
|---|---|---|
| `dev` | Local development, SQL logging, `ddl-auto=update` | IDE or Docker Compose |
| `staging` | Reserved for a staging environment | Currently placeholder files |
| `prod` | Hardened settings, `ddl-auto=validate`, minimal logging | Production deployment |

### Key Environment Variables

| Variable | Used By | Default | Description |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | All services | `dev` in Compose | Selects the active profile |
| `EUREKA_HOST` | All services | `localhost` | Eureka hostname used by dev configurations |
| `EUREKA_URL` / `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | Gateway, prod services | — | Full Eureka URL in production |
| `DB_HOST` | Auth, user, lead, analytics | `localhost` | MySQL hostname in dev |
| `AUTH_HOST` | Lead service | `localhost` | Auth host used by legacy JWK configuration |
| `USE_IP` | All services | `false` | Prefer container IPs for Eureka registration |
| `PORT` | All services (prod) | `8080` (`80` for gateway) | HTTP listen port |
| `DB_URL` | All services (prod) | — | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | All services (prod) | — | Database credentials |
| `SPRING_DATASOURCE_URL` / `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | All services | — | Standard Spring datasource overrides |
| `JWT_SIGNING_KEY` | Auth service (prod) | — | HS256 signing key, minimum 32 characters |
| `SMTP_USER` / `SMTP_PASS` | User service (prod) | — | Mail account credentials |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | User service | `smtp.gmail.com:587` | SMTP server |
| `PROD_CLOUDINARY_NAME` / `PROD_CLOUDINARY_KEY` / `PROD_CLOUDINARY_SECRET` | User service (prod) | — | Cloudinary credentials |
| `SPRING_THREADS_VIRTUAL_ENABLED` | All services | `true` in compose | Enables Java virtual threads |

> Configuration precedence follows Spring Boot: command-line arguments >
> environment variables > profile-specific files > base files.

---

## Authentication and Authorization

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant G as API Gateway
    participant A as jwt-auth-service
    participant U as user-service
    participant L as lead-service
    participant D as MySQL

    C->>G: POST /api/auth/login
    G->>A: Forward login request
    A->>U: Feign GET /sales-user/getBy/{email}
    U->>D: Load user and password hash
    U-->>A: User credentials and role
    A->>A: Verify password and sign JWT
    A-->>C: Token + user summary
    C->>G: GET /lead/dashboard (Bearer token)
    G->>L: Forward request with token
    L->>L: Validate signature, expiry, and authorities
    L->>D: Query dashboard data
    D-->>L: Aggregated results
    L-->>C: Dashboard response
```

### Login Example

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"admin123"}'
```

On Windows CMD (single line, double quotes):

```cmd
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"email\":\"admin@example.com\",\"password\":\"admin123\"}"
```

In PowerShell, `curl` is an alias for `Invoke-WebRequest`, so use `Invoke-RestMethod` instead:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body '{"email":"admin@example.com","password":"admin123"}'
```

Example response:

```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "user": {
      "id": 1,
      "email": "admin@example.com",
      "role": "ADMIN"
    }
  },
  "timestamp": "2026-01-01T10:00:00"
}
```

### Authenticated Request Example

```bash
curl http://localhost:8080/api/analytics/admin/dashboard?range=this_month \
  -H "Authorization: Bearer <token>"
```

### JWT Claims

| Claim | Meaning |
|---|---|
| `sub` | User email |
| `id` | User identifier |
| `authorities` | Granted authorities such as `ROLE_ADMIN` |
| `iat` / `exp` | Issued-at and expiry timestamps |

Tokens are signed with **HS256** and currently expire five hours after issuance. All
services must share the same signing secret; otherwise token validation fails.

### Roles and Permissions

| Role | Permissions |
|---|---|
| `ADMIN` | Lead create/read/update/delete; user create/read/update/delete |
| `SALES_USER` | Lead create/read/update |
| `LEAD` | No permissions |

At the HTTP layer, the services check authorities such as `ROLE_ADMIN` and
`ROLE_SALES_USER`. Some user endpoints additionally check fine-grained authorities such
as `user:create`.

---

## API Reference

All public requests should go through the gateway at `http://localhost:8080` and include
`Authorization: Bearer <token>` unless marked **Public**.

Most responses use this envelope:

```json
{
  "success": true,
  "message": "Human-readable result",
  "data": {},
  "timestamp": "2026-01-01T10:00:00",
  "path": "/request/path"
}
```

Some legacy endpoints return `ApiResponse` or a raw DTO. Error responses are handled by
each service's `GlobalExceptionHandler`.

### Auth Service — `/api/auth`

| Method | Path | Access | Description |
|---|---|---|---|
| `POST` | `/api/auth/login` | Public | Authenticate and receive a JWT |
| `PUT` | `/api/auth/forgot-password` | Public | Start the password-reset flow |
| `GET` | `/api/auth/health-check` | Public | Lightweight health message |

OpenAPI UI: `http://localhost:8084/swagger-ui.html`

### User Service — `/sales-user`

| Method | Path | Access | Description |
|---|---|---|---|
| `POST` | `/sales-user/create` | `ADMIN` / `user:create` | Create a sales user |
| `PUT` | `/sales-user/update/{id}` | `ADMIN` | Update a sales user |
| `GET` | `/sales-user/getAll` | `ADMIN` | List all sales users |
| `GET` | `/sales-user/getById/{id}` | `ADMIN`, `SALES_USER` | Get a sales user by ID |
| `GET` | `/sales-user/getBy/{email}` | Public | Internal lookup used by auth |
| `PUT` | `/sales-user/{id}/password` | Public | Update password after reset |
| `DELETE` | `/sales-user/deleteBy/{id}` | `ADMIN` | Delete a sales user |
| `GET` | `/sales-user/active` | Authenticated | Active-user summaries |
| `GET` | `/sales-user/active/count` | Authenticated | Count active users |
| `GET` | `/sales-user/isActive` | Authenticated | List active sales users |
| `GET` | `/sales-user/detailsBy/{id}` | Authenticated | Full user details |
| `PATCH` | `/sales-user/updateBy/{id}` | Authenticated | Partial user update |
| `POST` | `/sales-user/profile/pic/{id}` | Authenticated | Upload a profile picture (`multipart/form-data`) |
| `GET` | `/sales-user/profile/pic/{id}` | Authenticated | Fetch a profile-picture URL |
| `POST` | `/sales-user/invite` | Authenticated | Invite a sales user by email |
| `POST` | `/notifications/forgot-password` | Public | Internal mail trigger used by auth |

### Lead Service — `/lead`

| Method | Path | Access | Description |
|---|---|---|---|
| `POST` | `/lead/create` | Authenticated | Create a lead |
| `GET` | `/lead/getById/{id}` | Authenticated | Get a lead by ID |
| `GET` | `/lead/getAll` | Public | List all leads |
| `PUT` | `/lead/update/{id}` | Authenticated | Update a lead |
| `DELETE` | `/lead/delete/{id}` | `ADMIN`, `SALES_USER` | Delete a lead |
| `GET` | `/lead/getleadByOwner/{id}` | Authenticated | Leads for one owner |
| `GET` | `/lead/owners` | Authenticated | Distinct owners for filters |
| `GET` | `/lead/search?query=` | `ADMIN`, `SALES_USER` | Search, scoped to the caller's role |
| `GET` | `/lead/dashboard` | Authenticated | Global lead dashboard |
| `GET` | `/lead/dashboard/{userId}` | Authenticated | Sales performance for a user |
| `GET` | `/lead/source/getAll` | `ADMIN`, `SALES_USER` | List active lead sources |
| `POST` | `/lead/source/add?sourceName=` | `ADMIN`, `SALES_USER` | Add a lead source |
| `GET` | `/lead/source/suggest?q=` | Authenticated | Source autocomplete |
| `PUT` | `/leads/set-target/{userId}` | Authenticated | Create or update a sales target |
| `GET` | `/leads/get-target/{userId}` | Authenticated | Current-month target |

### Lead Service — Internal

These endpoints support service-to-service calls. They should not be exposed to
untrusted clients at the network edge.

| Method | Path | Description |
|---|---|---|
| `GET` | `/lead/internal/stats?start=&end=&ownerId=` | Aggregated stats for analytics |
| `GET` | `/lead/internal/user-performance?start=&end=&ownerId=` | Consolidated user performance |

### Analytics Service — `/analytics`

| Method | Path | Access | Description |
|---|---|---|---|
| `GET` | `/analytics/admin/dashboard?range=&ownerId=` | `ROLE_ADMIN` | Admin dashboard, optional owner filter |
| `GET` | `/analytics/sales-user/dashboard?range=` | `ROLE_ADMIN`, `ROLE_SALES_USER` | Dashboard scoped to the caller |
| `GET` | `/analytics/sales-user/dashboard/{userId}?range=` | `ROLE_ADMIN`, `ROLE_SALES_USER` | Performance dashboard for a user |

Supported `range` values: `today`, `this_week`, `this_month`, `this_year`, `total`.
The default is `this_month` or `total` depending on the endpoint.

---

## Data Model

The platform uses a shared MySQL schema. Schema creation and updates are managed by
Hibernate (`ddl-auto=update` in dev, `validate` in prod). There are currently no
migration scripts.

| Entity | Table | Key Fields | Notes |
|---|---|---|---|
| `Lead` | `leads` | company, contact name/email/phone, opportunity, value, status, source, owner, `ownerId`, remark, timestamps, actual close date | Core sales pipeline record |
| `User` | `user` | name, email, password hash, role, phone, avatar, DOB, active flag, embedded address/company/social links | Sales users and admins |
| `LeadSource` | lead-source table | source name | Dynamic source catalog |
| `SalesTarget` | `sales_targets` | userId, monthly/quarterly/yearly target, month, year | Per-user targets |
| `Invite` | invite table | email, temporary password, timestamps | Invitation tracking |
| `ResetToken` | reset-token table | userId, token, expiry, used flag | Model exists; persistence is currently disabled in the reset flow |

Relationships are intentionally shallow: leads reference owners by `ownerId` and owner
name rather than through JPA associations, and services exchange DTOs over HTTP.

---

## Testing

Each service contains a Spring Boot context-load test. Run tests per module:

```bash
cd <service-name>
mvn test
```

Examples:

```bash
cd lead-service && mvn test
cd user-service && mvn test
cd analytics-service && mvn test
```

The default tests may require reachable infrastructure (MySQL, Eureka) depending on the
Spring context. For a fast build without tests:

```bash
mvn clean package -DskipTests
```

Recommended next steps for the test suite:

- Add unit tests for services and mappers.
- Add `@WebMvcTest` coverage for controllers and security rules.
- Use **Testcontainers** for MySQL-backed integration tests.
- Add contract tests for Feign clients.

---

## CI/CD and Deployment

### Pipeline

The GitHub Actions workflow at `.github/workflows/main.yml` runs on every push to
`main`:

1. Checks out the repository and installs JDK 21 (Temurin) with Maven caching.
2. Configures QEMU and Docker Buildx for multi-architecture builds.
3. Authenticates to Docker Hub.
4. Builds each service with `mvn clean package -DskipTests`.
5. Builds and pushes `linux/amd64` and `linux/arm64` images tagged `latest` and with
   the short commit SHA.
6. Copies `docker-compose.prod.yml` to the target host over SCP.
7. Deploys over SSH with `docker compose pull` and `docker compose up -d --force-recreate`.

### Required GitHub Secrets

| Secret | Purpose |
|---|---|
| `DOCKER_USERNAME` | Docker Hub username |
| `DOCKER_PASSWORD` | Docker Hub access token or password |
| `HOST_IP` | Deployment server address |
| `SSH_USER` | SSH username |
| `SSH_PRIVATE_KEY` | Private key authorized on the server |

### Production Deployment

```bash
# On the target server, with images already published
docker compose -f docker-compose.prod.yml up -d
```

Production notes:

- Put the gateway behind a TLS-terminating reverse proxy or load balancer.
- Restrict direct access to service ports; only the gateway should be public.
- Supply all required production variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
  `JWT_SIGNING_KEY`, `EUREKA_URL`, SMTP, and Cloudinary values); the template does not
  provide secure defaults for them.
- Review the port mappings and image names in `docker-compose.prod.yml`; parts of the
  file still reflect the legacy deployment environment.
- Replace the default MySQL root credentials in the Compose file.
- Use `docker compose pull` instead of local builds on production hosts.

---

## Security

### Reporting

If you discover a security issue, do **not** open a public issue. Contact the
maintainers privately through the repository owner before disclosing details.

### Current Security Model

- JWTs are stateless and validated independently by each resource server.
- Authentication uses Spring Security's delegating password encoder. New users are
  currently stored with the `{noop}` prefix (plaintext), so enabling BCrypt or Argon2 is
  a high-priority hardening task.
- CORS is configured at the gateway; downstream services enforce authentication and
  role checks. A few lookup and reset endpoints are intentionally public and should be
  reviewed.
- Containers run as a non-root user.
- Actuator health endpoints are exposed for orchestration health checks.

### Hardening Checklist

- [ ] Move all real credentials out of source control and into environment variables or
      a secrets manager. Any credential that has ever been committed should be rotated.
- [ ] Replace the shared HS256 secret with asymmetric signing (RSA/EC) and a JWKS
      endpoint, or at minimum load the signing key from a secret store.
- [ ] Replace `{noop}` password storage with BCrypt or Argon2 and re-encode credentials
      on successful login.
- [ ] Restrict the gateway's allowed CORS origins to known front-end domains.
- [ ] Disable or protect Actuator endpoints that are not required in production.
- [ ] Enforce HTTPS/TLS everywhere, including service-to-service traffic where possible.
- [ ] Add rate limiting, request-size limits, and audit logging at the edge.
- [ ] Enable dependency and container image scanning in CI.
- [ ] Introduce database migrations (`Flyway` or `Liquibase`) and stop relying on
      Hibernate schema updates.
- [ ] Review public endpoints such as password update and user lookup, and bind them to
      a verified reset token instead of email/ID alone.
- [ ] Use a dedicated database user with least privilege instead of `root`.

> **Important:** The repository contains development credentials, SMTP settings, and
> third-party API keys in property and Compose files. Treat them as compromised if the
> repository has ever been shared publicly, rotate them immediately, and replace them
> with environment-based configuration before deploying.

---

## Troubleshooting

| Symptom | Likely Cause | Fix |
|---|---|---|
| `target/*.jar` not found during Docker build | JARs were not built before Compose | Run `mvn clean package -DskipTests` in every service, then rebuild |
| Services missing from Eureka | Wrong `EUREKA_HOST` or startup order | Start Eureka first; verify `EUREKA_HOST`; check `/actuator/health` |
| `401 Unauthorized` | Missing, expired, or invalid token | Log in again; verify the same signing secret is configured everywhere |
| `403 Forbidden` | Missing role or authority | Check the JWT `authorities` claim and endpoint `@PreAuthorize` rules |
| Database connection refused | MySQL not ready or wrong host | Wait for the health check; verify `DB_HOST` / datasource URL and schema name |
| Analytics reports lead service unreachable | `lead-service` is down or not registered | Start `lead-service`, check Eureka, inspect Feign logs |
| Invitation or reset email fails | SMTP credentials missing or invalid | Configure SMTP environment variables; check mail debug logs |
| Avatar upload fails | Cloudinary credentials missing | Configure Cloudinary name, key, and secret |
| CORS error from the browser | Origin not allowed | Update gateway CORS configuration and restart |
| Gateway starts but routes 404 | Incorrect path or service not registered | Confirm the route prefix and that the service appears in Eureka |

Useful commands:

```bash
docker compose ps
docker compose logs -f <service>
docker compose restart <service>
curl http://localhost:8761/eureka/apps
```

---

## Contributing

Contributions are welcome through pull requests.

### Workflow

1. Create a branch from `main` using a descriptive prefix:
   - `feat/<short-description>`
   - `fix/<short-description>`
   - `chore/<short-description>`
   - `docs/<short-description>`
2. Make focused changes and keep commits reasonably small.
3. Build and test the affected service:
   ```bash
   cd <service-name>
   mvn clean test
   ```
4. Update this README or relevant documentation when behavior or configuration changes.
5. Open a pull request describing:
   - What changed and why
   - How it was tested
   - Any configuration, migration, or deployment impact
   - Screenshots or sample requests for API changes

### Commit Convention

Use [Conventional Commits](https://www.conventionalcommits.org/):

```text
feat(lead): add owner-scoped dashboard filter
fix(auth): return 401 for invalid credentials
docs(readme): document environment variables
```

### Code Guidelines

- Keep the existing package-by-layer structure (`controller`, `service`, `dao`,
  `repository`, `dto`, `entity`, `config`, `exception`).
- Prefer constructor injection over field injection.
- Return consistent response envelopes and use the global exception handlers.
- Never commit secrets, tokens, passwords, or private keys.
- Keep profile-specific configuration out of code.

---

## Roadmap

- [ ] Add a root Maven reactor or BOM and align Spring Boot / Spring Cloud versions.
- [ ] Add API documentation to every service, not only the auth service.
- [ ] Replace the shared database with database-per-service ownership.
- [ ] Introduce Flyway or Liquibase migrations.
- [ ] Move the JWT signing key to configuration and adopt asymmetric keys with JWKS.
- [ ] Add comprehensive unit, integration, and contract tests (Testcontainers).
- [ ] Add pagination, sorting, and filtering to list endpoints.
- [ ] Add observability: Micrometer, Prometheus, distributed tracing, and structured logs.
- [ ] Add rate limiting and centralized audit logging at the gateway.
- [ ] Replace legacy "Inventotrack" naming in CI/CD and deployment paths.

---

## License

No open-source license is included in this repository. Unless a license is added, the
code is proprietary to Brain Inventory and its use is limited to authorized parties.
Contact the maintainers before reusing, distributing, or open-sourcing any part of the
project.

---

## Contact

- **Repository:** <https://github.com/vivek9589/Project-_LeadSphere>
- **Issues:** <https://github.com/vivek9589/Project-_LeadSphere/issues>
- **Maintainer:** Brain Inventory Engineering

For security reports, please contact the maintainers privately instead of opening a
public issue.
