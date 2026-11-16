# ShopKart Backend

Spring Boot REST API for the ShopKart storefront (Next.js frontend).
**Current version: 0.8.0 - Phase 8 complete (PostgreSQL, Flyway, transactions)** - see [CHANGELOG.md](CHANGELOG.md).

## Delivery phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Project skeleton, configuration, error handling, tracing | Done |
| 2 | Security and authentication (JWT, roles, lockout, rate limiting, audit log) | Done |
| 3 | Catalog: products, categories, banners, search, pagination | Done |
| 4 | Cart, orders, transaction management | Done |
| 5 | PayHere payments, reviews and ratings, wishlist, newsletter, password change, admin bootstrap | Done |
| 6 | Vendor stores, vendor product/order management, per-vendor shipments (order splitting) | Done |
| 7 | Docker, CI, observability (metrics, JSON logs), security hardening | Done |
| 8 | PostgreSQL + Flyway, SQL repositories, real transactions | Done |

## Tech stack

Java 21+, Spring Boot 4.1.1 (Maven, `com.example:backend`), Spring MVC, Spring Security 7 (JWT resource server, Nimbus),
Bean Validation, Actuator, springdoc-openapi 3.x, PostgreSQL via Spring `JdbcClient` (plain SQL) with Flyway migrations.
Two persistence modes: **memory** (default, no database needed, data lost on restart) and **postgres** (profile `postgres`).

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
| `vendor@shopkart.local` | `ChangeMe!12345` | CUSTOMER, VENDOR (owns the approved "Demo Vendor Store" with 2 products) |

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

## Database (Phase 8)

| Mode | How to select | Use for |
|---|---|---|
| `memory` (default) | nothing to configure | Quick local runs, most unit tests. Data is lost on restart |
| `postgres` | add the Spring profile `postgres` (`dev,postgres` or `prod,postgres`) | Everything real. Flyway creates and upgrades the schema at start-up |

```bash
# Local PostgreSQL
docker run -d --name shopkart-db -e POSTGRES_DB=shopkart -e POSTGRES_USER=shopkart -e POSTGRES_PASSWORD=shopkart -p 5432:5432 postgres:16-alpine

# Run the API against it (demo accounts and demo catalog are created in an empty database)
SPRING_PROFILES_ACTIVE=dev,postgres SPRING_DATASOURCE_PASSWORD=shopkart mvn spring-boot:run
```

* Connection settings (all environment variables): `SPRING_DATASOURCE_URL` (default `jdbc:postgresql://localhost:5432/shopkart`), `SPRING_DATASOURCE_USERNAME` (`shopkart`),
  `SPRING_DATASOURCE_PASSWORD`, `DB_POOL_SIZE` (10). Add `?sslmode=require` to the URL for a remote database.
* **Production requires the database**: the prod profile refuses to start with `app.persistence=memory` (see ProductionGuard).
* Schema changes: add a new file `src/main/resources/db/migration/V<n>__description.sql`. **Never edit an applied migration** (Flyway checks checksums and refuses to start).
* Transactions: checkout (stock reservation + order + cart clean-up + idempotency record) is one database transaction; order status changes and stock release are atomic;
  stock is reserved with `UPDATE ... WHERE stock >= quantity` plus `CHECK (stock >= 0)`; the order version check is `UPDATE ... WHERE version = ?`. See ADR-050 to ADR-058.
* Tests: the normal suite runs in memory. `PostgresPersistenceTest` starts a throw-away PostgreSQL with Docker (skipped without Docker). CI additionally runs **the whole suite against PostgreSQL**.
  To do the same locally: start the container above and run
  `SPRING_PROFILES_ACTIVE=dev,postgres SPRING_DATASOURCE_PASSWORD=shopkart mvn verify`.
* Backups, restore, upgrades and monitoring: [docs/OPERATIONS.md](docs/OPERATIONS.md).

## Docker, CI and operations (Phase 7)

```bash
cp .env.example .env            # fill in real values incl. POSTGRES_PASSWORD (the prod profile refuses dev values and http URLs)
docker compose up --build       # API on http://localhost:8080 + PostgreSQL (profiles prod,postgres)
SPRING_PROFILES_ACTIVE=dev,postgres docker compose up --build   # quick try with demo accounts and catalog
```

* GitHub Actions: build + all tests + Docker image build on every push/PR (`.github/workflows/ci.yml`), weekly CodeQL, Dependabot. **Push the repository to get a first
  full compile-and-test result from a real build environment.**
* Metrics: `GET /actuator/prometheus` with HTTP Basic (`APP_METRICS_USERNAME`/`APP_METRICS_PASSWORD`); includes shop counters (orders, payments, rejected payments, logins, lockouts, rate limiting).
* Logs: JSON (ECS) in prod with the correlation id on every line; the `AUDIT` logger carries security and business events.
* Hardening: instant access-token revocation (password change, store suspension), 1 MB request limit, production start-up guard, wildcard-CORS check, admin-only actuator.
* Full guides: [docs/OPERATIONS.md](docs/OPERATIONS.md) (run, monitor, alerts) and [docs/SECURITY.md](docs/SECURITY.md) (threat table, pre-release checklist, rotation, incident basics). Load test: `load-tests/k6-smoke.js`.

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
| `APP_PAYHERE_MERCHANT_ID`, `APP_PAYHERE_MERCHANT_SECRET` | dev: fake values | PayHere credentials (required outside dev) |
| `APP_PAYHERE_NOTIFY_URL`, `APP_PAYHERE_RETURN_URL`, `APP_PAYHERE_CANCEL_URL` | dev: localhost | PayHere callback and redirect URLs (required outside dev) |
| `APP_PAYHERE_SANDBOX` | `true` (prod: `false`) | Sandbox or live PayHere |
| `APP_FRONTEND_BASE_URL` | dev: `http://localhost:3000` | Storefront origin used in email links (required outside dev) |
| `APP_BOOTSTRAP_ADMIN_EMAIL`, `APP_BOOTSTRAP_ADMIN_PASSWORD` | blank (off) | Creates the first admin if none exists |
| `APP_METRICS_USERNAME`, `APP_METRICS_PASSWORD` | dev: `metrics` / dev password; prod: blank (closed) | Prometheus scraper credentials |
| `app.limits.max-request-bytes` | `1048576` | Largest accepted request body (413 above) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `none` | `native` behind a trusted reverse proxy |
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

## Payments, reviews, wishlist, newsletter, account (Phase 5)

| Endpoint | Purpose |
|---|---|
| `POST /api/v1/payments/orders/{orderId}/checkout` | Signed PayHere form fields for an unpaid `ONLINE` order (build a hidden form and POST it to `checkoutUrl`) |
| `GET /api/v1/payments/orders/{orderId}` | Payment attempts of my order |
| `POST /api/v1/payments/payhere/notify` | **Called by PayHere's servers.** Public, verified by signature, merchant id, amount and currency |
| `POST /api/v1/dev/payments/orders/{orderId}/simulate?result=SUCCESS\|FAILED\|CANCELLED` | **Dev profile only.** Plays PayHere through the real verification path |
| `GET /api/v1/admin/payments?status=` | All payments (look for `SUCCESS` with a refund note) |
| `GET /api/v1/products/{id}/reviews` | Public, paged (`sort`: `NEWEST`, `RATING_DESC`, `RATING_ASC`) |
| `POST /api/v1/products/{id}/reviews` | Review a product I received (verified purchase, one per product) |
| `GET /api/v1/reviews/mine`, `PUT/DELETE /api/v1/reviews/{id}` | My reviews; edit/delete (admins can delete any) |
| `GET /api/v1/wishlist`, `PUT/DELETE /api/v1/wishlist/{productId}` | Saved products (idempotent, max 200) |
| `POST /api/v1/newsletter/subscribers`, `/confirm`, `/unsubscribe` | Double opt-in newsletter (public, rate limited) |
| `GET /api/v1/admin/newsletter/subscribers?status=` | Subscriber list (ADMIN) |
| `POST /api/v1/users/me/password` | Change my password; signs out every session |

**PayHere flow**
1. Customer places an `ONLINE` order (`PENDING_PAYMENT`). 2. Frontend calls `.../checkout`, builds a form from `checkoutUrl` + `fields`, submits it.
3. PayHere calls `notify`; on a verified `status_code` 2 the order becomes `CONFIRMED`. The browser redirect to `return_url` is **never** trusted: after it, read the order status from the API.
4. Failed or cancelled payments leave the order payable until the expiry deadline; the customer can start checkout again.
5. A payment that arrives after the order was cancelled is recorded and flagged `refund required` (see admin payments).

**PayHere setup (sandbox)**: create a sandbox account, add a Domain/App in the dashboard (hostname only, no port), then set
`APP_PAYHERE_MERCHANT_ID`, `APP_PAYHERE_MERCHANT_SECRET`, `APP_PAYHERE_NOTIFY_URL` (must be reachable from the internet, e.g. an ngrok URL ending in
`/api/v1/payments/payhere/notify`), `APP_PAYHERE_RETURN_URL`, `APP_PAYHERE_CANCEL_URL`. Without them the dev profile uses a fake merchant and the simulator.
For live payments also set `APP_PAYHERE_SANDBOX=false`. The merchant secret is only ever used on the server.

**Reviews**: only customers with a `DELIVERED` order containing the product can review it. The product's `rating` and `reviewCount` are updated on every create, edit and delete.

**Newsletter**: sign-up sends a confirmation link (valid 48 h) pointing at `<frontend>/newsletter/confirm?token=...`; the page must `POST` the token to `/api/v1/newsletter/confirm`.
Unsubscribe works the same way (`/newsletter/unsubscribe`). In dev the "email" is written to the console log. **No real email provider is connected yet** (see limitations).

**First admin in production**: set `APP_BOOTSTRAP_ADMIN_EMAIL` and `APP_BOOTSTRAP_ADMIN_PASSWORD` (>= 10 chars) once; the admin is created if none exists. Change the password immediately and remove the variables.

## Vendors and order splitting (Phase 6)

**Becoming a vendor**
1. A signed-in customer applies: `POST /api/v1/vendor/store` `{name, description}` (store `PENDING`, one store per user, URL slug derived from the name).
2. An administrator approves: `PUT /api/v1/admin/stores/{id}/status` `{"status":"ACTIVE"}` (queue: `GET /api/v1/admin/stores?status=PENDING`).
   The owner gets the `VENDOR` role **in tokens issued after approval**, so the frontend must refresh the token or log in again.
3. Rejected stores can be edited by the owner (`PUT /api/v1/vendor/store`), which resubmits them. Suspending or rejecting a store removes the role,
   hides all of its products and signs the owner out; reinstating restores access but products stay hidden until the vendor re-enables them.

| Endpoint | Who | Purpose |
|---|---|---|
| `POST/GET/PUT /api/v1/vendor/store` | any signed-in user | Apply, see approval status, edit profile |
| `GET /api/v1/stores/{slug}` | public | Store page data (active stores only); products via `GET /api/v1/products?store={slug}` |
| `GET/POST/PUT/DELETE /api/v1/vendor/products` | VENDOR | Manage own products (DELETE = deactivate). Other sellers' products look like 404 |
| `GET /api/v1/vendor/orders`, `/{orderId}` | VENDOR | Own shipments; only own items and the delivery details needed to ship |
| `PUT /api/v1/vendor/orders/{orderId}/shipments/{shipmentId}/status` | VENDOR | `PROCESSING`, `SHIPPED` (optional `trackingNumber`), `DELIVERED`, `CANCELLED` |
| `GET /api/v1/admin/stores`, `PUT /api/v1/admin/stores/{id}/status` | ADMIN | Approve / reject / suspend / reinstate |
| `PUT /api/v1/admin/orders/{id}/shipments/{shipmentId}/status` | ADMIN | Move any shipment (e.g. the platform's own) |

**How splitting works**: one checkout creates **one order and one payment**, with **one shipment per seller** (products without a store belong to the platform, "ShopKart").
Order-level actions (payment confirmation, customer cancellation, admin status change) apply to all shipments. Each seller moves only their own shipment, and the order's status follows:
`DELIVERED` when all are delivered, `SHIPPED` when all have shipped, `PROCESSING` as soon as any is being prepared, otherwise `CONFIRMED`. Cancelled shipments are ignored unless all are cancelled.
Shipping is charged once per order (not per vendor). A vendor cancelling a shipment returns only that shipment's stock; if the order was already paid online it is flagged "Partial refund required" in the order history and audit log.
Vendors never see the customer's account or email, other sellers' items, payment data or order totals. Vendors cannot review their own products.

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
  controller/   Product, Category, Banner, Store, Cart, Order, Payment, Review, Wishlist, Newsletter, Auth, User + Vendor* + Admin* (+ Dev*) controllers
  service/      Product, Category, Banner, Cart, Order, Pricing, Payment (+ PayHereSigner), Review, Wishlist, Newsletter (+ EmailSender),
                Store, VendorProduct, VendorOrder, Account, User, Auth, Jwt, RefreshToken services + expiry scheduler
  repository/   interfaces + in-memory implementations (with seed data)
  model/        Product, Category, Banner, Cart, Order (+ items, shipments, status, address), Store, Payment, Review, WishlistItem, NewsletterSubscriber, User, Role, RefreshToken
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
* Pay online: after placing an `ONLINE` order call `POST /payments/orders/{id}/checkout`, then create a form (`method=POST`, `action=checkoutUrl`, one hidden input per `fields` entry) and submit it. On return, poll `GET /orders/{id}` until the status is `CONFIRMED`.
* Products now carry `soldBy` (store name or "ShopKart") and `storeSlug` (null for the platform): show "Sold by" and link to `/store/{slug}` (`GET /stores/{slug}`, products via `?store={slug}`).
* Orders now contain `shipments[]` (`soldBy`, `status`, `trackingNumber`, `items`, `history`): show one tracking block per shipment. The top-level `items` list is unchanged.
* "Become a seller": after an admin approves the store, refresh the access token (`/auth/refresh`) or log in again to get the `VENDOR` role, then use `/vendor/**`.
* Product pages: `rating`/`reviewCount` are on the product; load reviews from `/products/{id}/reviews`. Show the review form only to customers with a delivered order (the API answers 403 otherwise).
* Newsletter pages needed in Next.js: `/newsletter/confirm` and `/newsletter/unsubscribe` read `?token=` and POST it to the API.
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

* Seed products start with made-up ratings; real reviews move them from there.
* No vendor payouts, commission or settlement reports yet: vendors see their shipment subtotals only. Shipping revenue stays with the platform.
* Partial refunds for cancelled paid shipments are flagged, not executed (refunds are done in the PayHere dashboard).
* A product has exactly one seller (no multi-seller listings); a store belongs to one user (no staff accounts).
* **No email provider yet**: outside dev, newsletter emails are not delivered (`NoopEmailSender`). Add an SMTP/SES `EmailSender` before going live.
* Payments: no refunds API yet (refunds are done in the PayHere dashboard; the admin payment list shows what needs one). MD5 signatures are mandated by PayHere.
  Consider restricting the notify endpoint to PayHere's IP ranges at the proxy.
* Access tokens are checked against the user's token version on every request (one user lookup); with the database this lookup gets a small cache.
* Review text is stored as plain text; the storefront must render it escaped (React does by default).
* Consistency is achieved with locks, atomic stock reservation, compensation and optimistic locking (see ADR-023); real
  transactions apply in `postgres` mode. The expiry scheduler assumes a single running instance.
* An admin editing a product at the exact moment it is being bought can overwrite the sold counter in memory mode; the PostgreSQL repository never overwrites sales, rating or review figures (only the admin's explicit stock value is written).
* Text search is a simple "every word contained" match, not ranked full-text search; PostgreSQL full-text can replace it later.
* Admin product management only; vendor-scoped management arrives with store onboarding (Phase 5).
* Rate-limit counters and the unpaid-order job assume one instance; shared (Redis) limiting comes with multi-instance deployment.
* In `memory` mode everything resets on restart; with the `postgres` profile data is persistent. Rate-limit counters are per instance in both modes.
* Not yet compiled in the authoring environment (no Maven there): run `mvn clean test` and report failures.
* Email verification, password reset and multi-factor authentication are not implemented yet.
* Registration reveals whether an email is taken (409). Accepted trade-off for usability; rate limited.
* No Maven wrapper; run `mvn wrapper:wrapper` if wanted.

## Backlog (not part of the phased build)

* Real email provider (`EmailSender` implementation: SMTP/SES) so newsletter confirmations are delivered.
* Shared rate limiting and a small user cache (Redis) before running several instances; a lock for the scheduled jobs (e.g. ShedLock).
* Refund execution through the PayHere API; vendor payouts and commission; MFA, email verification and password reset; data export/delete.
* Full-text product search (PostgreSQL `tsvector`/`pg_trgm`) once the catalog grows.
* The Next.js storefront and admin/vendor dashboards, and the recommendation service, which consume this API.
