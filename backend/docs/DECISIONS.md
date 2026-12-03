# Decision log

One entry per significant decision. Newest last. Status: Accepted unless noted.

## Assumed defaults (confirm or change)

These were proposed before Phase 1 and used because no overrides were given. Any can be changed.

| # | Topic | Assumed default | Phase affected |
|---|---|---|---|
| A1 | Tenancy | Multi-tenant ready (`storeId` on products and order items); implemented in Phase 6 (see ADR-037) | 6 |
| A2 | Roles | Customer, Vendor, Admin (VENDOR granted by store approval, Phase 6) | 2 |
| A3 | Auth | JWT access + refresh tokens, BCrypt; no social login (implemented in Phase 2) | 2 |
| A4 | Payments | Mock gateway behind an interface; PayHere adapter later | 5 |
| A5 | Currency | LKR, configurable via `app.catalog.currency` (implemented in Phase 3) | 3 |
| A6 | Build | Maven, Java 21, Spring Boot 4.1.1 (taken from the project's pom) | 1 |
| A7 | API style | REST `/api/v1`, OpenAPI, problem+json errors | 1 |
| A8 | Data | In-memory dummy data behind repository interfaces; Flyway migrations for PostgreSQL | 3+ |
| A9 | Extras | Recommendation stubs, full reviews + wishlist | 5 |

## ADR-001 Lowercase packages, layer-based structure (Phase 1)
Java convention is lowercase packages and UpperCamelCase classes. Kept the original
layer-based layout (controller/service/repository/model) and root package `backend`.

## ADR-002 RFC 7807 problem+json for all errors (Phase 1)
Spring 6 `ProblemDetail` is built in and standard. Added stable `code`, `traceId`, `timestamp`.
Clients branch on `code`. Validation errors never echo rejected values.

## ADR-003 Correlation id per request (Phase 1)
Inbound id accepted only if it matches `^[A-Za-z0-9_-]{8,64}$` (prevents log injection), else a UUID
is generated. Stored in MDC, response header, log pattern and error bodies.

## ADR-004 Domain model separate from persistence (Phase 1)
`Product` is a plain record; API uses `ProductResponse`. A JPA entity will be added with the DB and
mapped, so storage details never reach services or the API contract.

## ADR-005 Timeouts everywhere (Phase 1)
Inbound: Tomcat connection/keep-alive timeouts, async request timeout. Outbound: connect 3s / read 10s
applied through a `RestClientCustomizer`. Timeouts map to 504; unreachable upstream to 503.
Circuit breaker / retry (Resilience4j) arrive with the first real outbound integration (Phase 5).

## ADR-006 Config validated at startup (Phase 1)
`@ConfigurationProperties` records with Bean Validation; prod profile requires explicit CORS origins.

## ADR-007 Target Spring Boot 4.1.1 (Phase 1, revised)
The project's pom uses Boot 4.1.1 (Spring Framework 7, Jackson 3). Phase 1 was first written for 3.3
and then migrated: `starter-webmvc`, springdoc 3.x, new `@WebMvcTest` package, `@MockitoBean`.
Outbound timeouts use a plain `ClientHttpRequestFactory` to avoid depending on Boot client APIs that moved between modules.
Open point: springdoc 3.0.1 is the version confirmed for Boot 4.0; if Swagger fails on 4.1, bump `springdoc.version`.

## ADR-008 JWT access tokens (HS256) via Spring's resource server (Phase 2)
Spring Security's built-in Nimbus support signs and verifies tokens, so there is no extra JWT library and
versions are managed by Boot. HS256 with a >= 32 char secret from the environment; the decoder pins the algorithm and
checks issuer and expiry. Access tokens live 15 minutes. Upgrade path: RS256 with a key pair (change `JwtConfig` only).

## ADR-009 Opaque rotating refresh tokens (Phase 2)
Refresh tokens are random, stored only as SHA-256 hashes, single-use, grouped in families. Reusing a used token revokes the
family (theft response). Chosen over long-lived JWTs because they can be revoked. Delivered in the JSON body for now;
HttpOnly cookie delivery is an open option (would need CSRF protection back).

## ADR-010 Generic login errors and lockout (Phase 2)
Wrong password, unknown email, disabled and locked accounts return one message and status to prevent account
enumeration; a dummy hash check equalises timing. 5 consecutive failures lock the account for 15 minutes. Trade-off: a
locked user is not told why. Registration still returns 409 for a taken email (usability over enumeration resistance;
mitigated by rate limiting).

## ADR-011 CSRF disabled, stateless sessions (Phase 2)
Authentication uses an Authorization header, which browsers do not attach automatically, so CSRF does not apply.
Revisit if tokens move into cookies.

## ADR-012 In-memory rate limiter (Phase 2)
Fixed window per client IP on `/api/v1/auth/**` (10 per minute). Simple and dependency-free but per instance and
IP-based (proxy headers are not trusted by default). Replace with Redis/bucket4j before running several instances.

## ADR-013 Errors from security filters use the global handler (Phase 2)
Filters run before Spring MVC, so 401/403/429 are produced by passing an exception to the `HandlerExceptionResolver`.
This keeps one error format and one place (`GlobalExceptionHandler`) to maintain.

## ADR-014 Roles come only from the server (Phase 2)
Public registration always creates CUSTOMER. ADMIN/VENDOR accounts are created by trusted code only (dev seeder now,
admin tooling later). Admin routes are protected by both a URL rule and `@PreAuthorize`.

## ADR-015 Normalised categories (Phase 3)
Resolves the open "string vs table" item: categories are their own entity (id, unique slug, name, order, active) and products
reference `categoryId`. Responses still include the category name (`category`) for compatibility, plus `categorySlug`.
A category with products cannot be deleted (409).

## ADR-016 Soft delete for products (Phase 3)
`DELETE /admin/products/{id}` sets `active=false`. Orders (Phase 4) must keep referring to purchased products; hiding is safer than removing.

## ADR-017 Paged list envelope; arrays for home sections (Phase 3)
The main list returns `PageResponse` (items + counters). Featured and best-selling stay plain arrays because the home page
only needs a short list. Page size is capped at 50 to bound response size and query cost.

## ADR-018 Short public caching (Phase 3)
Catalog reads set `Cache-Control: public, max-age=60` (categories 300). Spring Security's default `no-store` is overridden only
on these responses. Cost: admin edits take up to a minute to appear. Authenticated responses are never cached.

## ADR-019 URL allow-list for admin-provided URLs (Phase 3)
Image and link URLs are stored and later rendered by the storefront, so only `https://` or site-relative values are accepted.
This blocks stored XSS (`javascript:`, `data:`) and open redirects (`//host`).

## ADR-020 In-memory search semantics (Phase 3)
Text search requires every word to be contained in name, brand or description (case-insensitive). Adequate for dummy data;
with PostgreSQL use full-text search (tsvector) or `pg_trgm`. The repository interface hides the difference.

## ADR-021 Admin-only catalog writes for now (Phase 3)
Vendor ownership needs stores and vendor onboarding, which arrive in Phase 5. Until then only ADMIN can write catalog data.
`storeId` will be added to products when that exists (multi-tenant assumption A1).

## ADR-022 Server-side cart, items and prices never come from the client (Phase 4)
The cart lives on the server per user; checkout reads it. Prices are read from the catalog at view time and frozen into the order
at placement, so a client cannot choose prices, and later catalog edits never change past orders. Guest carts stay in the browser
and are merged after login (lenient merge).

## ADR-023 Consistency without database transactions (Phase 4)
Until PostgreSQL is connected, checkout uses: an atomic all-or-nothing stock reservation, compensation (release stock if a later step
fails), idempotency keys for retried requests, optimistic locking (version check) for order status changes, and "release exactly once"
(stock goes back only for the request that wins the CANCELLED transition). Each building block maps directly to SQL: a single
`@Transactional` checkout, `UPDATE ... WHERE stock >= ?` per row in id order, a unique constraint on (user, idempotency key), and
`@Version` on the order row. Tests hammer the last-unit and duplicate-checkout cases from several threads.

## ADR-024 One order = one shipment for now (Phase 4)
Per-vendor splitting (an earlier requirement) needs products to belong to stores, which arrives with vendor onboarding in Phase 5.
The order model (immutable items with snapshots) is ready for it: a split will create one order group with several vendor orders.

## ADR-025 Stock is reserved at checkout, not at "add to cart" (Phase 4)
Cart additions only check availability. Reserving at checkout avoids hoarding stock in abandoned carts. Online-payment orders hold
their reservation for `unpaid-order-ttl` (30 min) and are then cancelled automatically; cash-on-delivery orders are confirmed at once.

## ADR-026 Idempotency keys (Phase 4)
`Idempotency-Key` is required for `POST /orders`, scoped per user, remembered 24 h, bound to a hash of the request body. Same key +
same body returns the original order; same key + different body is a 409; a failed attempt releases the key so the client can retry.

## ADR-027 Order state machine and traceability (Phase 4)
Allowed moves are enforced in one place (`OrderStatus.canTransitionTo`). Every change is appended to the order's history with time,
note and actor (user id, or none for the system), and logged to the `AUDIT` logger.

## ADR-028 Phase 5 scope split (Phase 5)
Vendor stores and per-vendor order splitting were moved to their own phase (6). They change the order model and several API shapes
from Phase 4, so mixing them with payments would have made both harder to review. Phase 5 therefore delivers payments, reviews,
wishlist, newsletter, password change and the first-admin bootstrap. Hardening/Docker/database is Phase 7.

## ADR-029 Payments stay keyed to the order (Phase 5)
A payment belongs to one order (PayHere `order_id` is our order number). When vendor splitting arrives, shipments will live
inside the order, so the customer still pays once and no payment code has to change.

## ADR-030 Never trust the browser redirect; verify the server notification (Phase 5)
An order is confirmed only by a notification whose MD5 signature (constant-time compare), merchant id, order reference, amount and
currency all match our records. On PostgreSQL, payment writers lock the parent order row before reading attempts. The order confirmation and payment record commit together. A dispute supersedes success and remains terminal for that attempt. The merchant secret
and the checkout hash are computed on the server only.

## ADR-031 Late payments are recorded, not lost (Phase 5)
If money arrives for an order that already expired or was cancelled, the stock is not re-reserved; the payment is stored with a
"refund required" note and an audit event, and appears in the admin payment list.

## ADR-032 Payment simulation only in dev (Phase 5)
`DevPaymentSimulator` and its controller exist only under `@Profile("dev & !prod")`. They build a genuinely signed notification and call the same
handler as PayHere, so the verification code is exercised without a PayHere account. Credentials for real sandbox use come from environment variables.

## ADR-033 Reviews need a delivered purchase; statistics are kept incrementally (Phase 5)
Only customers with a DELIVERED order containing the product may review (verified purchase), once per product. The product's average
and count are updated from a running sum on each change, so seed ratings remain a baseline. Rounding is to 2 decimals; a recompute
from the review table is the long-term (database) approach.

## ADR-034 Newsletter: double opt-in, hashed tokens, POST confirmations (Phase 5)
Nobody is subscribed without confirming; sign-up answers identically for known and unknown addresses; tokens are stored as SHA-256 hashes;
links go to the storefront which POSTs the token, so mail scanners that open links cannot confirm or unsubscribe anyone. Email delivery
sits behind `EmailSender`: dev logs the message, other profiles currently send nothing until a real provider is added.

## ADR-035 Password change revokes all refresh tokens (Phase 5)
Changing the password requires the current one and signs the user out of every session. Access tokens are stateless and remain valid until
they expire (15 minutes); a token deny-list is a possible hardening step if this window is unacceptable.

## ADR-036 First admin from the environment (Phase 5)
Public registration only creates customers, so production needs a way to get its first administrator: optional
`APP_BOOTSTRAP_ADMIN_*` variables create one at startup if none exists. It is a bootstrap aid, not a user-management feature.

## ADR-037 Shipments inside the order, one payment (Phase 6)
Order splitting is modelled as shipments inside a single order rather than several orders. The customer pays once (payment code unchanged,
ADR-029), sees one order with several shipments, and a vendor update and an admin update are protected by the same optimistic lock because
the shipments are part of the order aggregate. The order's own status is derived from its shipments (`OrderStatus.derive`), so it can never
disagree with them. Single-seller orders behave exactly as in Phase 4.

## ADR-038 Order-level actions apply to all shipments, vendor actions to one (Phase 6)
Payment confirmation, customer cancellation, expiry and the admin order status endpoint move every shipment that can make the move; vendors and
the admin shipment endpoint move exactly one. Cancelling a whole order is refused once any shipment has shipped (cancel the rest individually).
Moving a shipment to CONFIRMED/PENDING_PAYMENT is never allowed (only payment does that), so a vendor cannot "confirm" an unpaid order.

## ADR-039 Role grants follow approval; every vendor call re-checks the store (Phase 6)
The VENDOR role is added when an administrator approves a store and removed when it is suspended or rejected (with product hiding and refresh-token
revocation). Because access tokens are stateless and keep their old roles until they expire, vendor services additionally require the caller's store to be
ACTIVE, so a suspension takes effect immediately.

## ADR-040 Vendors get the minimum customer data (Phase 6)
Vendors see their own items, shipment status and the delivery name, phone, address and note, but never the customer's account id or email, other sellers'
items, payment data or order totals.

## ADR-041 Shipping is per order, no payouts yet (Phase 6)
Shipping is charged once per order and stays with the platform. Commission, payouts and settlement reports are out of scope; vendors see shipment subtotals.
A paid shipment cancelled by a vendor is flagged for a partial refund (order history + audit log); the refund itself is manual in the PayHere dashboard.

## ADR-042 One store per user, one seller per product, products hidden on suspension (Phase 6)
A user owns at most one store and a product has exactly one seller (or the platform). Suspension hides all of the store's products; reinstating does not
silently republish them, the vendor re-enables them. Vendors cannot review their own products.

## ADR-043 Phase 7 split: packaging first, database next (Phase 7)
The original Phase 7 (database + Docker + hardening) was split. Docker, CI, observability and hardening come first because they are small, low-risk,
and give a real build environment (CI) that finally compiles and tests everything; the PostgreSQL migration (a large rewrite of every repository and
the transaction model) follows as Phase 8, on a codebase that CI has confirmed to be green.

## ADR-044 Access-token revocation by per-user token version (Phase 7)
Tokens carry a `tv` claim equal to the user's token version; a validator compares it on every request, so bumping the version (password change,
store suspension) kills all older tokens instantly and exactly. Chosen over a timestamp cut-off (JWT `iat` has one-second precision, which
makes "issued before the change" ambiguous) and over a token deny-list (needs storage and clean-up). Cost: one user lookup per request,
to be cached once the database is used. Also invalidates tokens of deleted or disabled users.

## ADR-045 Metrics behind HTTP Basic on a dedicated security chain (Phase 7)
Prometheus scrapers support Basic auth natively but not user JWTs, and a Bearer header would be parsed as a JWT by the main chain. A small first chain
matches only the metrics endpoints; with no credentials configured they are closed entirely. All other actuator paths (except health) are ADMIN-only.
A separate management port would be an alternative where the network can isolate it.

## ADR-046 Business metrics emitted from the audit loggers (Phase 7)
Security and order events already pass through `SecurityAuditLogger` and `OrderAuditLogger`, so counters are incremented there, keeping services free of
metrics code and guaranteeing every audited event is also counted. Tags are low-cardinality only (no ids, emails or order numbers).

## ADR-047 Fail-fast production guard (Phase 7)
In the `prod` profile start-up is refused with one message listing every unsafe setting (development secrets, fake PayHere merchant, http or
localhost URLs, wildcard CORS), on top of the existing validation of required values. Misconfiguration is far cheaper to find at boot than in production.

## ADR-048 Request size limit by Content-Length (Phase 7)
A filter rejects declared bodies over 1 MB with 413 before parsing. Chunked requests without Content-Length are not covered, so the reverse proxy
must keep its own limit. No endpoint needs large bodies (no file uploads yet).

## ADR-049 Containers: minimal, non-root, read-only (Phase 7)
Multi-stage build keeps compilers out of the runtime image; the app runs as an unprivileged user; compose drops all capabilities, forbids privilege
escalation and mounts the root filesystem read-only (only /tmp is writable). The heap is sized from the container limit and an OutOfMemoryError exits
the process so the orchestrator restarts it.

## ADR-050 Plain SQL (JdbcClient) instead of JPA (Phase 8)
The domain model is immutable records with explicit rules, and the critical operations need exact SQL: `UPDATE ... WHERE stock >= ?` for stock,
`UPDATE ... WHERE version = ?` for the order lock, `INSERT ... ON CONFLICT DO NOTHING` for idempotency and uniqueness, `FOR UPDATE` for carts.
With JPA these would be fought through entities, lazy loading, cascade rules and dirty checking, and the code could not be compiled or run where it was written.
Explicit SQL is easier to review and to reason about. Cost: more boilerplate and hand-written row mappers. The repository interfaces are unchanged, so either approach can be swapped in later.

## ADR-051 Two persistence modes behind the same interfaces (Phase 8)
`app.persistence=memory` (default) keeps the fast, database-free mode for development and most unit tests; the `postgres` profile selects the SQL repositories.
In memory mode a stand-in DataSource and a no-op transaction manager stop Spring Boot from trying to open a connection, and Flyway/SQL init/health are switched off by properties
(no reliance on auto-configuration class names, which changed in Boot 4). The prod profile refuses the memory mode.

## ADR-052 Flyway owns the schema (Phase 8)
All tables are created by versioned migrations, validated on start (an edited applied migration stops the app). Constraints live in the database as a second line of defence
(`CHECK (stock >= 0)`, unique email/slug/owner/review/idempotency key, foreign keys). Migrations must stay backward compatible with the previous app version so rollbacks of the app are possible.

## ADR-053 Transaction boundaries (Phase 8)
One transaction per business operation, opened in the service: checkout; order-level and shipment-level status change together with the version check and stock release.
Repositories join the surrounding transaction (REQUIRED) and open their own when called alone. Idempotency claim, payment recording and individual reads/writes stay outside (they must be
visible immediately to concurrent requests). Business "failures" (not enough stock) are returned as values, not exceptions, so they never mark a transaction rollback-only.

## ADR-054 Stock reservation without exceptions (Phase 8)
`reserveStock` decrements each product with a conditional UPDATE in id order (no deadlocks); if any product fails, the ones already taken are returned inside the same transaction and the
shortfalls are reported. No partial state is ever visible, and the check is done by the database, so two buyers of the last unit cannot both win.

## ADR-055 Security-critical user fields have their own statements (Phase 8)
`save(user)` writes only enabled/failed-login/lock state; password, roles and token version are updated by dedicated statements (`token_version = token_version + 1` is atomic).
A login finishing while the user changes their password can therefore never restore the old password hash or an old token version.

## ADR-056 Orders stored relationally with one history table (Phase 8)
An order is a header row plus item, shipment and status-history rows (one history table with a nullable shipment id). This keeps vendor queries (`shipments.store_id`), "delivered purchase"
checks (`order_items.product_id`) and reporting simple SQL. The aggregate is loaded with three queries per page (no N+1). Item snapshots and shipments are written once; later changes
update status/tracking and rewrite the (small) history inside the same transaction as the version check.

## ADR-057 Demo data only in dev, copied from the in-memory seeds (Phase 8)
`DevCatalogSeeder` fills an empty database with the same 8 categories, 31 products and 3 banners as the in-memory mode by reusing those seeds, so ids and behaviour match in both modes and
the existing tests run unchanged. Production starts empty; the catalog is created through the admin API.

## ADR-058 CI proves both modes (Phase 8)
The normal build runs in memory. A second CI job runs the entire test suite against a PostgreSQL service container (`SPRING_PROFILES_ACTIVE=dev,postgres`), so every API, concurrency and
transaction test is exercised on the real database without duplicating tests. A focused Testcontainers test covers database-only guarantees (constraints, atomic claims) for developers with Docker.
