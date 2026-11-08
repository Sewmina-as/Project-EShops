# Changelog

Format: [Keep a Changelog](https://keepachangelog.com). Newest first.

## [0.1.1] - 2026-11-07 - Aligned with Spring Boot 4.1.1
### Changed
- `pom.xml` rebuilt from the project's own pom (Boot 4.1.1, `com.example:backend`): added validation, actuator and springdoc 3.0.1; JPA/PostgreSQL commented out until the DB is connected.
- Tests: `@WebMvcTest` import moved to `org.springframework.boot.webmvc.test.autoconfigure`; `@MockBean` -> `@MockitoBean`.
- `HttpClientConfig` now exposes a `ClientHttpRequestFactory` (Spring Framework only) instead of a Boot `RestClientCustomizer`.
- `CorsConfig`: qualified the injected `CorsConfigurationSource` (Spring MVC registers a second one, which broke startup).
- `GlobalExceptionHandler`: `getAllValidationResults()` (removed in Spring 7) -> `getParameterValidationResults()`.
- Removed deprecated `@Nullable` import; removed Jackson-2-only date setting and the redundant health-probe key from application.yml.

## [0.1.0] - 2026-11-07 - Phase 1: skeleton, errors, tracing

### Added
- Maven project (Java 21, Spring Boot 3.3.5) with web, validation, actuator, springdoc.
- Profile-based configuration (`dev`, `prod`), graceful shutdown, Tomcat and async timeouts.
- `AppProperties`: validated, typed `app.*` configuration.
- Config-driven CORS (`CorsConfig`); mandatory outbound connect/read timeouts (`HttpClientConfig`).
- `GlobalExceptionHandler`: RFC 7807 responses with `code`, `traceId`, `timestamp`, field `errors`;
  generic 500 (no leaks); mapping for upstream timeout (504), upstream failure (502/503).
- Exception family: `ApiException`, `ResourceNotFoundException`, `BadRequestException`,
  `ConflictException`, `ExternalServiceException`; stable `ErrorCode` enum.
- `CorrelationIdFilter` (X-Correlation-Id, MDC, log-injection safe) and `RequestLoggingFilter`.
- OpenAPI docs (dev only), actuator health probes.
- Tests: context smoke test, service, filter, and web-layer error-contract tests.
- Documentation: README, API.md, DECISIONS.md.

### Changed (migrated from the original source)
- Packages renamed to lowercase (`Controllers` -> `controller`, etc.).
- `productListHomePageService` -> `ProductService`; `ProductListHomePageController` -> `ProductController`.
- Endpoint base path `/products` -> `/api/v1/products`.
- `Product` JPA entity -> immutable domain record + `ProductResponse` DTO; `ProductRepository`
  is now an interface with an in-memory dummy implementation (JPA deferred until the DB is connected).
- `ResourceNotFoundException` now extends `ApiException`.
- Hard-coded CORS rule replaced by properties.
