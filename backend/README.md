# ShopKart Backend

Spring Boot REST API for the ShopKart storefront (Next.js frontend).
**Current version: 0.1.1 - Phase 1 complete (Spring Boot 4 aligned)** (see [CHANGELOG.md](CHANGELOG.md)).

## Delivery phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Project skeleton, configuration, error handling, tracing | Done |
| 2 | Security and authentication (JWT, roles, rate limiting) | Next |
| 3 | Catalog: products, categories, banners, search, pagination | Planned |
| 4 | Cart, orders, transaction management | Planned |
| 5 | Payments, reviews, wishlist, newsletter, admin | Planned |
| 6 | Tests, hardening, Docker | Planned |

## Tech stack

Java 21, Spring Boot 4.1.1 (Maven, `com.example:backend`), Spring MVC, Bean Validation, Actuator, springdoc-openapi 3.x.
Data is in-memory dummy data for now. The JPA and PostgreSQL dependencies from your pom are present but commented out in `pom.xml`; uncomment them and add `spring.datasource.*` when connecting the DB.

## Run

```bash
mvn spring-boot:run                 # dev profile, http://localhost:8080
mvn test                            # unit + web-layer tests
```

* Swagger UI (dev only): http://localhost:8080/swagger-ui.html
* Health: http://localhost:8080/actuator/health
* Products: http://localhost:8080/api/v1/products

Production: `SPRING_PROFILES_ACTIVE=prod APP_CORS_ALLOWED_ORIGINS=https://your-frontend java -jar target/backend-0.0.1-SNAPSHOT.jar`

## Configuration

| Property / env var | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` (debug logs, Swagger) or `prod` |
| `PORT` | `8080` | HTTP port |
| `app.cors.allowed-origins` / `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000` (required in prod) | Allowed browser origins |
| `app.http-client.connect-timeout` | `3s` | Outbound connect timeout |
| `app.http-client.read-timeout` | `10s` | Outbound read timeout |
| `server.tomcat.connection-timeout` | `10s` | Inbound header read timeout |
| `spring.mvc.async.request-timeout` | `30s` | Async request limit |
| `server.shutdown` | `graceful` (30s) | Finish in-flight requests on SIGTERM |

Secrets (JWT key, DB password, payment keys) will come from environment variables only; never commit them.

## Project structure

```
src/main/java/backend
  BackendApplication.java      entry point
  config/                      AppProperties, CORS, outbound HTTP timeouts, OpenAPI
  controller/                  HTTP layer only (no business logic)
  service/                     business logic
  repository/                  storage interfaces + in-memory implementation
  model/                       domain records
  dto/                         API request/response types
  exception/                   ErrorCode, ApiException family, GlobalExceptionHandler
  filter/                      CorrelationIdFilter, RequestLoggingFilter
src/main/resources             application.yml, application-dev.yml, application-prod.yml
docs/                          API.md, DECISIONS.md
```

Layering rule: controller -> service -> repository. Controllers never touch repositories;
entities never leave the repository layer; every file starts with a Javadoc comment.

## Error format

Every error is RFC 7807 `application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Resource not found",
  "status": 404,
  "detail": "Product not found with id 99",
  "instance": "/api/v1/products/99",
  "code": "RESOURCE_NOT_FOUND",
  "traceId": "6f1c...",
  "timestamp": "2026-11-07T09:00:00Z",
  "errors": [{ "field": "id", "message": "must be greater than 0" }]
}
```

`errors` appears only for validation failures. `traceId` equals the `X-Correlation-Id`
response header and appears in every log line. Full code list: [docs/API.md](docs/API.md).
Unexpected exceptions return a generic 500; details go to the log only.

## Notes for the frontend

* Product endpoints moved from `/products` to **`/api/v1/products`** (response fields unchanged).
* Send an optional `X-Correlation-Id` (8-64 chars `A-Z a-z 0-9 _ -`); otherwise the server generates one.
* Branch on the `code` field of errors, not on message text.

## Known limitations (Phase 1)

* Not yet compiled or tested in the authoring environment (no Maven/network available there): run `mvn test` first and report any failure.
* No Maven wrapper included; run `mvn wrapper:wrapper` if you want one.
* No authentication yet: all endpoints are public until Phase 2.
* Image URLs are placeholders from picsum.photos.
