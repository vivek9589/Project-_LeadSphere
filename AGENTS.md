# AGENTS.md (LeadSphere)

## Repo shape
- Java 21 / Maven Spring Boot microservices; **no root reactor POM**. Each service (`eureka-server`, `gateway`, `jwt-auth-service`, `user-service`, `lead-service`, `analytics-service`) is built independently. `leadsphere-parent/` is a scaffold POM, not the build entrypoint.
- Main packages follow `controller/service/dao/repository/dto/entity/config/exception` under `com.braininventory.leadsphere...`.
- API surface is behind `gateway` (port 8080). Route mapping is code-driven in `gateway/src/main/java/com/braininventory/leadsphere/Gateway/config/GatewayConfig.java` (`/api/auth/**`, `/lead/**`, `/sales-user/**`, `/analytics/**`); gateway also contains legacy/secondary routing config in `application.yml`.

## Commands (run from the relevant service directory)
- Build: `mvn clean package -DskipTests` (CI does this per service; see `.github/workflows/main.yml`).
- Run locally: `mvn spring-boot:run -Dspring-boot.run.profiles=dev` (Eureka first, then gateway, then other services).
- Tests: `mvn test` (default tests are Spring context loads; may require configured MySQL/Eureka depending on service/profile).
- Single test class: `mvn -Dtest=LeadServiceApplicationTests test` (or any test class name) from that service dir.
- Docker local stack: build JARs for all 6 services first, then `docker compose up --build -d` from repo root. Dockerfiles copy `target/*.jar`, so Compose build fails without prebuilt artifacts.

## Runtime/config gotchas
- Spring profiles are per-service (`application.properties` + `application-{dev,staging,prod}.properties`; gateway also uses `application.yml`). Dev uses MySQL `usersdb` defaults (`root/password` in config) and Eureka host via `EUREKA_HOST`/`DB_HOST` envs.
- Service version skew is real: `lead-service` uses Spring Boot 3.4.1 / Spring Cloud 2024.0.0; most others use 3.5.9 / 2025.0.1. Keep dependency changes consistent within the touched service unless intentionally aligning versions.
- Auth is stateless JWT (HS256). `jwt-auth-service` issues tokens (`JwtTokenService`); resource services validate with a shared hardcoded HS256 secret in their `SecurityConfig` (`jwt-auth-service` also has its own security config/filter). If you change signing/validation, update all services consistently.
- Feign calls propagate bearer tokens (`FeignClientConfig` / interceptors). Analytics aggregates via lead-service internal endpoints (`/lead/internal/**`); treat internal endpoints as service-to-service.
- `docker-compose.prod.yml` and GitHub Actions still use legacy "Inventotrack"/`inveniocore` naming/paths/images and include real-looking secrets; do not copy secrets into code/docs, and verify naming before changing deploy behavior. CI builds/pushes multi-arch images on pushes to `main` and deploys via SSH.

## When changing code
- Preserve existing endpoint paths and response-envelope conventions (`ApiResponse` / `StandardResponse`) used by clients/gateway.
- Prefer config/profile/env changes over hardcoding environment values; prod profile expects env-provided DB/Eureka/SMTP/Cloudinary/JWT settings.
- There is no DB migration tool (Hibernate schema management only). Schema-impacting entity changes need manual verification against `dev` (`update`) and `prod` (`validate`) expectations.
