# T-Mobile-style Phone Inventory API

A REST API for managing phone-store inventory. Built with Spring Boot 4 on Java 26
and demonstrates JWT-secured RBAC, JPA + MySQL, Redis caching, Spring Retry with
exponential backoff, Micrometer/Prometheus metrics, structured logging, AOP, a
sealed-exception–driven global handler, and JUnit + Testcontainers integration tests.

## Stack

| Layer            | Choice                                                                  |
|------------------|-------------------------------------------------------------------------|
| Runtime          | Java 26, virtual threads enabled                                        |
| Framework        | Spring Boot 4.0.6 (Spring Framework 7)                                  |
| Persistence      | Spring Data JPA + Hibernate, MySQL 9, Flyway migrations                 |
| Cache            | Redis 8 via Spring Cache abstraction                                    |
| Security         | Spring Security 6 + JJWT (stateless JWT, BCrypt password hashing)       |
| Validation       | Jakarta Bean Validation 3                                               |
| Observability    | Spring Boot Actuator + Micrometer + Prometheus + Grafana                |
| Resilience       | Spring Retry (exponential backoff) on transient DB faults               |
| Cross-cutting    | AspectJ — `LoggingAspect` records per-service latency to Micrometer     |
| API docs         | springdoc-openapi (Swagger UI at `/swagger-ui.html`)                    |
| Boilerplate      | Lombok (`@Getter`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`)    |
| Logging          | Logback with rolling file appender + MDC (`traceId`, `spanId`, `user`)  |
| Tests            | JUnit 5, Mockito, Spring Security Test, Testcontainers (MySQL + Redis)  |

## Java 26 features used

- **Records** for all DTOs and config-properties beans.
- **Sealed exception hierarchy** (`DomainException` permits 3 concrete exceptions).
- **Pattern matching for `switch`** in `GlobalExceptionHandler` over the sealed root.
- **Text blocks** and `var` throughout.
- **Streams only** for iteration over collections (no `for`/`while` loops).
- **Virtual threads** (`spring.threads.virtual.enabled=true`) for request handling.

## Architecture

```
api/         REST controllers + @RestControllerAdvice global handler
service/     Transactional services with @Cacheable / @Retryable / Micrometer @Timed
repository/  Spring Data JPA repositories
domain/      JPA entities (Product, InventoryAdjustment), enums
dto/         Request/response records with Bean Validation
mapper/      Entity <-> DTO mapping
security/    JWT issuance + parsing, RBAC, AppUser entity
config/      SecurityConfig, RedisCacheConfig, OpenApiConfig, @ConfigurationProperties
exception/   sealed DomainException hierarchy
observability/ AspectJ LoggingAspect (records latency to Micrometer)
```

## Roles

| Role    | Read  | Adjust stock | Create / update product | Delete product |
|---------|-------|--------------|--------------------------|----------------|
| ADMIN   | yes   | yes          | yes                      | yes            |
| MANAGER | yes   | yes          | yes                      | no             |
| STAFF   | yes   | yes          | no                       | no             |
| VIEWER  | yes   | no           | no                       | no             |

Rules are enforced both at the URL level (`SecurityConfig`) and at the method level
(`@PreAuthorize` on the controllers).

## Quick start

### 1. External dependencies

```bash
docker compose up -d   # mysql, redis, prometheus, grafana
```

| Service     | URL                         | Credentials       |
|-------------|-----------------------------|-------------------|
| MySQL       | localhost:3306              | inventory / inventory |
| Redis       | localhost:6379              | -                 |
| Prometheus  | http://localhost:9090       | -                 |
| Grafana     | http://localhost:3000       | admin / admin     |

### 2. Run the app

```bash
mvn spring-boot:run
```

On first start, `DemoUserSeeder` inserts four demo users with BCrypt-hashed
passwords using the configured `PasswordEncoder`.

| Username | Password         | Roles                             |
|----------|------------------|-----------------------------------|
| admin    | admin-password   | ADMIN, MANAGER, STAFF, VIEWER     |
| manager  | manager-password | MANAGER, STAFF, VIEWER            |
| staff    | staff-password   | STAFF, VIEWER                     |
| viewer   | viewer-password  | VIEWER                            |

### 3. Authenticate and call the API

```bash
# Get a JWT
TOKEN=$(curl -s -H 'Content-Type: application/json' \
  -d '{"username":"manager","password":"manager-password"}' \
  http://localhost:8080/api/v1/auth/login | jq -r '.accessToken')

# Create a product
curl -s -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{
        "sku":"APL-IPH17-256-BLK",
        "name":"iPhone 17",
        "brand":"Apple",
        "model":"iPhone 17",
        "deviceType":"PHONE",
        "color":"Black",
        "storageGb":256,
        "price":999.99,
        "quantityAvailable":25,
        "reorderThreshold":5
      }' \
  http://localhost:8080/api/v1/products | jq

# List products
curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/products?active=true&page=0&size=20' | jq

# Adjust stock (sale)
curl -s -X PATCH \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"delta":-3,"reason":"SALE","note":"POS-1"}' \
  http://localhost:8080/api/v1/products/<id>/stock | jq
```

## Endpoints

| Method | Path                                | Roles                  | Notes                       |
|--------|-------------------------------------|------------------------|-----------------------------|
| POST   | `/api/v1/auth/login`                | public                 | Returns a JWT               |
| GET    | `/api/v1/products`                  | any role               | Paged list (default 20)     |
| GET    | `/api/v1/products/{id}`             | any role               | Cached in Redis             |
| POST   | `/api/v1/products`                  | MANAGER, ADMIN         | Validated                   |
| PUT    | `/api/v1/products/{id}`             | MANAGER, ADMIN         | Validated                   |
| PATCH  | `/api/v1/products/{id}/stock`       | STAFF, MANAGER, ADMIN  | Delta-based, audit recorded |
| DELETE | `/api/v1/products/{id}`             | ADMIN                  | Soft delete (sets active=false) |

OpenAPI docs and an interactive client are exposed at:

- `http://localhost:8080/v3/api-docs`
- `http://localhost:8080/swagger-ui.html`

## Caching

`ProductService` annotates reads with `@Cacheable` and writes with `@CacheEvict` /
`@Caching`. Caches `product` (per-id) and `products-page` (per-page-key) live in
Redis with a 10-minute TTL and a `tmobile-inventory::` key prefix
(`RedisCacheConfig`).

## Retry / resilience

Writes use `@Retryable` against `CannotAcquireLockException`,
`DeadlockLoserDataAccessException`, and `TransientDataAccessResourceException`.
Attempts and backoff multiplier are tunable via `inventory.retry.*`:

```yaml
inventory:
  retry:
    max-attempts: 3
    initial-delay-ms: 200
    multiplier: 2.0
    max-delay-ms: 2000
```

## Observability

- Health:     `GET /actuator/health` (probes enabled for k8s)
- Metrics:    `GET /actuator/metrics`
- Prometheus: `GET /actuator/prometheus` — scraped at 10s interval by the
  `prometheus` service in `docker-compose.yml`
- Service-method latency is captured by `LoggingAspect` into the
  `inventory.service.latency{operation=…}` timer.
- Per-operation counters/timers via Micrometer's `@Counted` / `@Timed` on
  `ProductService`.

Logback writes both console and rotating file (`logs/tmobile-inventory.log`) with
MDC fields `traceId`, `spanId`, and `user` (populated by `JwtAuthenticationFilter`).

## Global error handling

`GlobalExceptionHandler` returns RFC 7807 `ProblemDetail` responses for:

- The sealed `DomainException` hierarchy (pattern-matching `switch` chooses status)
- `MethodArgumentNotValidException` / `ConstraintViolationException` (400 with a
  `violations` map of field → message)
- `OptimisticLockingFailureException` → 409
- `AuthenticationException` / `BadCredentialsException` → 401
- `AccessDeniedException` → 403
- Any other `Exception` → 500 (logged with full stack trace)

## Tests

```bash
mvn test            # unit tests only
mvn verify          # also runs Testcontainers e2e tests (requires Docker)
```

- `ProductServiceTest` — Mockito-driven unit tests of the service layer.
- `InventoryApiE2ETest` — Spring Boot test against MySQL + Redis containers via
  Testcontainers; exercises login → create → adjust → fetch, role-based access
  rejection, and validation error rendering.

## Environment overrides

| Variable                    | Default                                                                       |
|-----------------------------|-------------------------------------------------------------------------------|
| `INVENTORY_JWT_SECRET`      | dev-only secret in `application.yml` (override in any non-dev environment)    |
| `SPRING_DATASOURCE_*`       | localhost MySQL                                                               |
| `SPRING_DATA_REDIS_*`       | localhost Redis                                                               |

To disable the demo-user seeder (e.g. in prod), activate the
`disable-seed` profile.
