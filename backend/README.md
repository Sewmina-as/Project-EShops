# ShopKart Backend

Spring Boot REST API for the ShopKart storefront (Next.js frontend).
**Current version: 0.4.0 - Phase 4 complete (cart, orders, transactions)** - see [CHANGELOG.md](CHANGELOG.md).

## Delivery phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Project skeleton, configuration, error handling, tracing | Done |
| 2 | Security and authentication (JWT, roles, lockout, rate limiting, audit log) | Done |
| 3 | Catalog: products, categories, banners, search, pagination | Done |
| 4 | Cart, orders, transaction management | Done |
| 5 | Payments, reviews, wishlist, newsletter, vendors/stores, admin bootstrap | Next |
| 6 | Tests, hardening, Docker | Planned |

## Tech stack

Java 21+, Spring Boot 4.1.1 (Maven, `com.example:backend`), Spring MVC, Spring Security 7 (JWT resource server, Nimbus),
Bean Validation, Actuator, springdoc-openapi 3.x. Data is in-memory for now. The JPA and PostgreSQL dependencies are
commented out in `pom.xml`; enable them and add `spring.datasource.*` when connecting the DB.

## Run

```bash
mvn spring-boot:run      # dev profile, http://localhost:8080
mvn clean test           # all tests
```

* Swagger UI (dev only): http://localhost:8080/swagger-ui.html (use **Authorize** to paste an access token)
* Health: http://localhost:8080/actuator/health
* Products (public): http://localhost:8080/api/v1/products

### Dev accounts (dev profile only, in-memory, recreated on every start)

| Email | Password | Roles |
|---|---|---|
| `admin@shopkart.local` | `ChangeMe!12345` | ADMIN, CUSTOMER |
| `customer@shopkart.local` | `ChangeMe!12345` | CUSTOMER |

Never run the `dev` profile in production: it seeds these public accounts and uses a built-in dev signing key.

### Production

```
SPRING_PROFILES_ACTIVE=prod
APP_JWT_SECRET=<random string, at least 32 characters>
APP_CORS_ALLOWED_ORIGINS=https://your-frontend
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

The app refuses to start if `APP_JWT_SECRET` is missing or shorter than 32 characters. Prod has no seeded users
(an admin bootstrap arrives with Phase 5).

## Configuration

| Property / env var | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` or `prod` |
| `PORT` | `8080` | HTTP port |
| `APP_JWT_SECRET` / `app.security.jwt.secret` | dev fallback only | HS256 signing key (>= 32 chars), required in prod |
| `app.security.jwt.issuer` | `shopkart-backend` | Verified `iss` claim |
| `app.security.jwt.access-token-ttl` | `15m` | Access-token lifetime |
| `app.security.jwt.refresh-token-ttl` | `7d` | Refresh-token lifetime |
| `app.security.max-failed-attempts` | `5` | Failed logins before lockout |
| `app.security.lock-duration` | `15m` | Lockout length |
| `app.security.rate-limit.auth-requests` / `.window` | `10` / `1m` | Per-IP limit on `/api/v1/auth/**` |
| `app.security.strict-csp` | `false` (`true` in prod) | Strict Content-Security-Policy header |
| `app.orders.max-line-quantity` / `max-cart-lines` | `20` / `50` | Cart limits |
| `app.orders.shipping-fee` / `free-shipping-threshold` | `350.00` / `10000.00` | Flat shipping and the subtotal from which it is free |
| `app.orders.unpaid-order-ttl` | `30m` | Auto-cancel time for unpaid online orders |
| `app.orders.expiry-check-millis` | `60000` | How often the expiry job runs |
| `app.cors.allowed-origins` / `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Allowed browser origins |
| `app.http-client.connect-timeout` / `.read-timeout` | `3s` / `10s` | Outbound call timeouts |
| `server.tomcat.connection-timeout` | `10s` | Inbound header timeout |
| `spring.mvc.async.request-timeout` | `30s` | Async request limit |

Secrets come from environment variables only; never commit them.

## Authentication flow (for the frontend)

1. `POST /api/v1/auth/register` -> 201 (creates a CUSTOMER).
2. `POST /api/v1/auth/login` -> `{accessToken, tokenType, expiresIn, refreshToken}`.
3. Send `Authorization: Bearer <accessToken>` on protected calls (access token lives 15 minutes).
4. On a 401 with an expired token, call `POST /api/v1/auth/refresh` with the refresh token. **Refresh tokens are
   single-use**: store the new pair from the response and discard the old one.
5. `POST /api/v1/auth/logout` with the refresh token ends the session.

Protected so far: `GET /api/v1/users/me` (any user) and everything under `/api/v1/admin/**` (ADMIN).
Public: catalog reads (products, categories, banners), auth endpoints, health.

## Catalog (Phase 3)

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/products` | Paged search. Filters: `q`, `category` (slug), `minPrice`, `maxPrice`, `minRating`, `featured`, `inStock`; `sort`: `NEWEST` (default), `PRICE_ASC`, `PRICE_DESC`, `RATING`, `POPULAR`, `NAME_ASC`; `page` (from 0), `size` (1-50, default 12) |
| `GET /api/v1/products/featured?limit=8` | Home page "Featured Products" (plain array) |
| `GET /api/v1/products/best-selling?limit=8` | Home page "Best Selling Products" (plain array) |
| `GET /api/v1/products/{id}` | Product detail (inactive products return 404) |
| `GET /api/v1/categories`, `/{slug}` | Category row / menu, with product counts |
| `GET /api/v1/banners?placement=HERO\|PROMO` | Live banners (switched on and inside their date window) |
| `/api/v1/admin/products`, `/categories`, `/banners` | ADMIN CRUD. Product DELETE is a soft delete (deactivate) |

* Public catalog responses are cached for 60 s (categories 5 min) via `Cache-Control`; admin changes may take that long to appear.
* Prices are decimals with a `currency` code (`app.catalog.currency`, default LKR); `discountPercent` is computed.
* Image and link URLs saved by admins must be `https://` or site-relative; `javascript:`, `data:` and `//host` are rejected.
* Seed data (31 products, 8 categories, 3 banners, in memory) mirrors the storefront design and is reset on every start.

## Cart and orders (Phase 4)

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/cart` | Cart with current prices, availability flags and a price preview (subtotal, shipping, total) |
| `POST /api/v1/cart/items` | Add a product `{productId, quantity}` (merges with an existing line) |
| `PUT /api/v1/cart/items/{productId}` | Set the exact quantity |
| `DELETE /api/v1/cart/items/{productId}` / `DELETE /api/v1/cart` | Remove one item / empty the cart |
| `POST /api/v1/cart/merge` | Merge the browser's guest cart after login (lenient: skips unavailable items, clamps quantities) |
| `POST /api/v1/orders` | Checkout. **Requires an `Idempotency-Key` header.** Body: `shippingAddress`, `paymentMethod` (`CASH_ON_DELIVERY` or `ONLINE`), optional `note` |
| `GET /api/v1/orders`, `/{id}` | My orders (paged, newest first) / one order with items and status history |
| `POST /api/v1/orders/{id}/cancel` | Cancel while PENDING_PAYMENT or CONFIRMED; stock is released |
| `GET /api/v1/admin/orders`, `/{id}` | All orders (filter `status`) / any order |
| `PUT /api/v1/admin/orders/{id}/status` | Move an order along its life cycle |

**Checkout rules**
* Items and prices come from the server-side cart, never from the request. Prices are frozen into the order.
* Stock is reserved all-or-nothing at checkout; two buyers cannot get the last unit. A failed checkout keeps the cart.
* `Idempotency-Key` (8-64 chars `A-Z a-z 0-9 _ -`): generate one per checkout attempt, reuse it when retrying. A retry returns the original order (HTTP 200, header `Idempotent-Replay: true`); the same key with a different body returns 409.
* Shipping: flat fee below the free-shipping threshold (see configuration), free above; the cart preview uses the same rule.
* `CASH_ON_DELIVERY` orders start `CONFIRMED`; `ONLINE` orders start `PENDING_PAYMENT` and are cancelled automatically after `app.orders.unpaid-order-ttl` (stock returned). Phase 5 adds the payment callback that confirms them.
* Status flow: `PENDING_PAYMENT -> CONFIRMED -> PROCESSING -> SHIPPED -> DELIVERED`; cancellation is possible until `PROCESSING` (customers only until `CONFIRMED`). Every change is recorded in the order history with who did it.
* Another user's order looks like a missing one (404). Concurrent status changes use optimistic locking (409 on conflict).

## Security summary

* Stateless JWT (HS256, algorithm pinned, issuer and expiry verified); roles from the `roles` claim.
* Default deny: every URL not explicitly public requires a token. Roles are never accepted from request bodies.
* Passwords: delegating encoder (BCrypt), 10-72 characters with a letter and a digit; never logged or returned.
* Same generic error for wrong password, unknown email, disabled and locked accounts; timing equalised.
* Account lockout after 5 consecutive failures for 15 minutes.
* Refresh tokens: random, stored hashed, rotated on every use; reuse of an old token revokes the whole session family.
* Per-IP rate limit on auth endpoints with `Retry-After`; correlation id on every response.
* Security headers (nosniff, frame deny, no-cache, referrer policy, HSTS over HTTPS, strict CSP in prod).
* Audit log (`AUDIT` logger): register, login success/failure, lockout, refresh, token reuse, logout, rate limit.
* CSRF is disabled on purpose because tokens travel in a header, not a cookie.

## Project structure

```
src/main/java/backend
  BackendApplication.java
  config/       AppProperties, CorsConfig, HttpClientConfig, InfrastructureConfig, OpenApiConfig, DevDataSeeder
  security/     SecurityConfig, JwtConfig, entry point / access-denied handlers, rate limiter, audit logger
  controller/   Product, Category, Banner, Cart, Order, Auth, User + Admin* controllers (HTTP only)
  service/      Product, Category, Banner, Cart, Order, Pricing, User, Auth, Jwt, RefreshToken services + expiry scheduler
  repository/   interfaces + in-memory implementations (with seed data)
  model/        Product, Category, Banner, Cart, Order (+ items, status, address), User, Role, RefreshToken
  dto/          request/response types, PageResponse, ValidationPatterns
  util/         Slugs
  exception/    ErrorCode, ApiException family, GlobalExceptionHandler
  filter/       CorrelationIdFilter, RequestLoggingFilter, RateLimitFilter
src/main/resources   application.yml, application-dev.yml, application-prod.yml
docs/                API.md, DECISIONS.md
```

Layering rule: controller -> service -> repository. Every file starts with a Javadoc comment.

## Error format

Every error is RFC 7807 `application/problem+json` with `code`, `traceId`, `timestamp` and, for validation, `errors[]`.
Full list of codes: [docs/API.md](docs/API.md). Unexpected exceptions return a generic 500; details go to the log only.

## Notes for the frontend

* Checkout: send header `Idempotency-Key: <crypto.randomUUID()>` generated **once per checkout attempt**; on timeout or network error
  retry with the **same** key and the same body. Generate a new key only when the customer changes the order.
* The cart response flags problems per line (`issue`: `UNAVAILABLE`, `OUT_OF_STOCK`, `INSUFFICIENT_STOCK`); show them and
  block checkout while `hasIssues` is true. Guest carts: keep them in the browser and send them to `POST /cart/merge` after login.
* Order and cart responses are never cached (`no-store`).
* Product endpoints live at `/api/v1/products` (moved in Phase 1).
* **Breaking in 0.3.0:** `GET /api/v1/products` now returns a page object `{items, page, size, totalItems, totalPages, hasNext}`
  instead of an array. For the home page use `/products/featured` and `/products/best-selling` (plain arrays).
  Product objects gained fields (`description`, `brand`, `originalPrice`, `discountPercent`, `currency`, `categoryId`,
  `categorySlug`, `reviewCount`, `inStock`, `featured`); `price` is still a number.
* **Unknown or non-public paths now return 401 (not 404) when no token is sent**; this is intentional (default deny).
* Send an optional `X-Correlation-Id` (8-64 chars `A-Z a-z 0-9 _ -`).
* Branch on the `code` field, not message text.
* Token storage: keeping the refresh token in `localStorage` exposes it to XSS. A later phase can move it to an
  HttpOnly cookie (this would require re-enabling CSRF protection).

## Known limitations

* Product `rating` and `reviewCount` are seed values until reviews exist (Phase 5).
* Orders are not yet split per vendor: products have no store until vendor onboarding (Phase 5), so one order = one shipment.
* Online payment is not wired yet: `ONLINE` orders wait for Phase 5 (an admin can confirm one manually for testing).
* Consistency is achieved with locks, atomic stock reservation, compensation and optimistic locking (see ADR-023); real
  transactions arrive with the database. The expiry scheduler assumes a single running instance.
* An admin editing a product at the exact moment it is being bought can overwrite the sold counter (in-memory only; the DB version uses `@Version`).
* Text search is a simple "every word contained" match, not ranked full-text search; PostgreSQL full-text can replace it later.
* Admin product management only; vendor-scoped management arrives with store onboarding (Phase 5).
* Users and tokens are in memory: everything resets on restart, and rate-limit counters are per instance.
* Not yet compiled in the authoring environment (no Maven there): run `mvn clean test` and report failures.
* Email verification, password reset and multi-factor authentication are not implemented yet.
* Registration reveals whether an email is taken (409). Accepted trade-off for usability; rate limited.
* No Maven wrapper; run `mvn wrapper:wrapper` if wanted.
