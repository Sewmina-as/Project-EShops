# Changelog

Format: [Keep a Changelog](https://keepachangelog.com). Newest first.

## [0.8.0] - 2026-11-10 - Phase 8: PostgreSQL, Flyway and real transactions

### Added
- PostgreSQL persistence through plain SQL (`JdbcClient`) for every store: users, refresh tokens, idempotency keys, categories, products, banners, stores,
  carts, orders (with items, shipments and status history), payments, reviews, wishlists, newsletter subscribers.
- Flyway migrations: `V1__baseline_schema.sql` (tables, constraints incl. `CHECK (stock >= 0)`, uniqueness for email, slugs, one store per user, one review per product) and `V2__indexes.sql`.
- Two persistence modes: `memory` (default) and `postgres` (profile `postgres`, `application-postgres.yml`); stand-in DataSource/transaction manager keep memory mode free of any database.
- Real transactions: checkout (reservation + order + cart + idempotency record) and order/shipment status changes with stock release are atomic.
- Atomic stock reservation in SQL (all-or-nothing, no exceptions needed), single-statement rating statistics, optimistic order locking, atomic idempotency claim and refresh-token revocation.
- `DevCatalogSeeder` (dev + postgres) loads the demo catalog; `MaintenanceJob` purges old refresh tokens and idempotency keys.
- Docker Compose with a PostgreSQL service; CI job running the **entire test suite against PostgreSQL**; `PostgresPersistenceTest` (Testcontainers, skipped without Docker).
- Production guard: the prod profile requires the database.
- Docs: database sections in README and OPERATIONS (backup, restore, upgrades, pool monitoring), SECURITY updates, ADR-050 to ADR-058.

### Changed
- `UserRepository` gains `updatePassword`, `updateRoles`, `incrementTokenVersion` (security-critical fields are never overwritten by a stale save); `ProductRepository` gains `setActive`.
- Deactivating a product no longer rewrites its stock; the SQL `update` leaves sales, rating and review figures untouched.
- `OrderService` uses a `TransactionTemplate` (no-op in memory mode).
- New dependencies: JDBC starter, Flyway, PostgreSQL driver, Testcontainers (test).

## [0.7.0] - 2026-11-10 - Phase 7: Docker, CI, observability and hardening

### Added
- Dockerfile (multi-stage, non-root, container-aware heap), docker-compose (read-only filesystem, no capabilities), `.env.example`, `.dockerignore`.
- GitHub Actions: build + tests + image build, weekly CodeQL, Dependabot (Maven, Docker, Actions).
- Prometheus metrics at `/actuator/prometheus` behind HTTP Basic (separate security chain); shop counters (`BusinessMetrics`) for orders, payments, rejected payments, logins, lockouts, rate limiting, stock shortfalls, checkout replays.
- Structured JSON (ECS) logging in prod; health probes; `/actuator/info` with build info (ADMIN only); all other actuator paths admin-only.
- Instant access-token revocation: tokens carry the user's token version, checked on every request; bumped on password change and store suspension/rejection.
- Request size limit (413 `PAYLOAD_TOO_LARGE`), wildcard-CORS-with-credentials check, `ProductionGuard` (refuses dev secrets, fake PayHere merchant, http/localhost URLs in prod).
- Docs: `docs/OPERATIONS.md`, `docs/SECURITY.md`; k6 load test.
- Tests: token-version validator, business metrics, production guard, CORS rule, operations endpoints (health, metrics auth, info, oversized request), revocation after password change and suspension.

### Changed
- Password change and store suspension now invalidate access tokens immediately (previously up to 15 minutes); tests updated (401 instead of 403 for a suspended vendor's old token).
- Main security chain is ordered after the metrics chain; `SERVER_FORWARD_HEADERS_STRATEGY` configurable.

## [0.6.0] - 2026-11-08 - Phase 6: vendor stores and per-vendor shipments

### Added
- Vendor stores: application, admin approval queue, rejection with resubmission, suspension and reinstatement; public store lookup; `GET /products?store=<slug>`.
- `VENDOR` role granted on approval and removed on suspension/rejection (with product hiding and sign-out); every vendor operation also checks the store is ACTIVE.
- Vendor product management (`/vendor/products`) scoped strictly to the vendor's own store; products carry `storeId`, responses carry `soldBy` and `storeSlug`.
- Order splitting: one order and one payment with one shipment per seller; shipments inside the order (same optimistic lock), tracking numbers, per-shipment history.
- Vendor order work (`/vendor/orders`): own shipments only, minimal customer data; shipment status changes with rules; admin shipment endpoint.
- Order status derived from shipment statuses (`OrderStatus.derive`); vendor cancellation releases only that shipment's stock and flags partial refunds for paid orders.
- Vendors cannot review their own products; checkout refuses products of non-active stores.
- Dev seed: `vendor@shopkart.local` with an approved demo store and two products.
- Tests: derivation rules, store life cycle and roles, vendor product isolation, end-to-end order splitting (payment once, per-vendor fulfilment, cancellations, suspension).

### Changed
- `OrderResponse` gains `shipments[]`; `ProductResponse` gains `soldBy`, `storeSlug`; `AdminProductResponse` gains `storeId`, `storeName`.
- `Product`/`OrderItem` gain `storeId`; `Order` gains `shipments`; `User` roles can change at runtime.
- Order-level transitions now apply to every shipment that can make the move (single-seller orders behave exactly as before).

## [0.5.0] - 2026-11-08 - Phase 5: payments, reviews, wishlist, newsletter, account security

### Added
- PayHere payments: signed checkout form (`POST /payments/orders/{id}/checkout`), verified server notifications (`/payments/payhere/notify`:
  signature, merchant id, amount, currency; idempotent; never downgrades SUCCESS), payment attempts per order, admin payment list.
- Orders confirm automatically on successful payment; late payments on cancelled orders are recorded and flagged for refund.
- Dev-only payment simulator that signs notifications and uses the real verification path.
- Reviews and ratings: verified-purchase rule, one per product, edit/delete, admin moderation, public paged list, running product rating statistics.
- Wishlist (idempotent add/remove, cap 200, inactive products hidden).
- Newsletter with double opt-in (hashed tokens, 48 h confirmation, unsubscribe), `EmailSender` abstraction, admin subscriber list.
- Password change (`POST /users/me/password`) that revokes all refresh tokens; audit events.
- First-admin bootstrap from environment variables.
- Rate limiting now has separate buckets for auth, newsletter and password change.
- Tests: signature formulas, payment flows (forged, wrong amount, duplicate, retry, expiry), reviews and statistics, wishlist, newsletter, password change, bootstrap.

### Changed
- `User.passwordHash` is mutable; `ProductRepository.applyReviewChange`; `OrderRepository.findByOrderNumber` / `existsDeliveredPurchase`;
  `RefreshTokenRepository.revokeAllForUser`; `OrderService.confirmPayment`.
- New required settings outside dev: PayHere credentials/URLs and `APP_FRONTEND_BASE_URL` (startup fails fast if missing).
- `UserController.me` uses `CurrentUser`.

## [0.4.0] - 2026-11-08 - Phase 4: cart, orders and transactions

### Added
- Server-side cart (`/api/v1/cart`): add, set quantity, remove, clear, guest-cart merge; availability flags and price preview.
- Checkout and order history (`/api/v1/orders`): idempotent placement, order detail with status history, customer cancellation.
- Admin order management (`/api/v1/admin/orders`): list/filter, detail, status transitions with a state machine.
- All-or-nothing stock reservation and release on the product repository (no overselling under concurrency).
- Idempotency store (`Idempotency-Key`, 24 h, per user, bound to the request body hash).
- Optimistic locking on orders (version check on every status change).
- Frozen price/name/address snapshots in orders; order numbers (`SK-YYYYMMDD-XXXXXX`); status history with actor.
- Pricing rules shared by cart and checkout (flat shipping, free above threshold); settings under `app.orders.*`.
- Scheduler cancelling unpaid online orders after the TTL and returning their stock.
- Order audit events on the `AUDIT` logger.
- Tests: end-to-end cart/checkout API, concurrency (last unit, duplicate checkout), idempotency, expiry, stock reservation, state machine.

### Changed
- `ProductRepository`: `reserveStock` / `releaseStock`; `insert`/`update` serialised with reservations.
- `PageResult.slice` helper; CORS exposes `Idempotent-Replay` and `Location`.

## [0.3.0] - 2026-11-08 - Phase 3: catalog

### Added
- Public catalog: paged/filterable/sortable product search, featured and best-selling lists, product detail,
  categories with product counts, live banners (HERO / PROMO, optional date window).
- Admin management (ADMIN only): products (create, replace, soft delete), categories (delete blocked while products exist), banners.
- Normalised `Category` model; `Product` extended (description, brand, original price/discount, review count, stock,
  sold count, featured, active flag, timestamps); `Banner` model.
- `PageResponse` envelope, `ProductSort`, repository search contract (`ProductSearchQuery`, `PageResult`).
- `Cache-Control: public` on catalog reads (60 s; categories 5 min).
- Validation: bounded page/size, price range, URL allow-list for images/links (blocks `javascript:`/`data:`/`//host`), hex colours, slugs.
- Configurable currency (`app.catalog.currency`, default LKR).
- Seed data: 31 products (one out of stock, one inactive), 8 categories, 3 banners.
- Tests: repository search/sort/paging unit tests, end-to-end catalog and admin API tests.

### Changed
- **Breaking:** `GET /api/v1/products` returns a page object, not an array; `ProductResponse` has more fields.
- `ProductService`/`ProductRepository` redesigned around search queries; `ProductControllerTest` now covers the error contract with a mocked service.
- Security: categories and banners GETs are public.

## [0.2.0] - 2026-11-08 - Phase 2: security and authentication

### Added
- Spring Security (stateless, default deny, CSRF off by design) with JWT resource server (HS256, Nimbus); roles from the `roles` claim.
- Endpoints: `POST /api/v1/auth/{register,login,refresh,logout}`, `GET /api/v1/users/me`, `GET /api/v1/admin/users` (ADMIN).
- Users with hashed passwords (delegating BCrypt encoder), password policy, normalised unique email.
- Refresh tokens: random, stored hashed, single-use rotation, reuse detection revokes the family.
- Account lockout (5 failures / 15 min), generic login errors, timing equalisation.
- Per-IP rate limiting on `/api/v1/auth/**` with `Retry-After` (429).
- `AUDIT` logger for security events; request/password/token values masked in logs and `toString()`.
- Security headers, optional strict CSP (prod), JWT bearer scheme in Swagger.
- 401/403 rendered by the global handler (same problem+json format, `WWW-Authenticate: Bearer`).
- Startup validation of JWT settings (missing/short secret stops the app).
- Dev-profile seeder with two well-known accounts.
- Tests: end-to-end auth flow, service tests (lockout, rotation, reuse), rate-limiter unit tests.

### Changed
- `CorsConfig`: CORS is applied inside the security chain; the standalone CorsFilter registration was removed.
- `ProductControllerTest` now runs against the full context with security; unauthenticated unknown routes return 401.
- `pom.xml`: added security, oauth2 resource server/jose, spring-security-test.
- `GlobalExceptionHandler`: handlers for `AccessDeniedException` (403) and `AuthenticationException` (401).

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
