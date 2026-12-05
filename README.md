# Multi-seller e-commerce for Sri Lanka

**Version 1.0.0 · Kadevia Marketplace**

Kadevia lets customers buy from independent stores in one checkout and track each seller’s shipment under one order. Sellers apply to open a store, manage their own catalog, and fulfill their own shipments. Administrators decide which stores can trade and oversee orders and payments.

For example, a customer can buy an Arc Desk Lamp and a Coastline Journal from two stores, enter a delivery address once, and receive one order confirmation. The lamp can ship while the journal is still being prepared. Each seller sees only the part of the order they fulfill.

[Run locally](#run-locally) · [Marketplace workflows](#marketplace-workflows) · [Architecture](#architecture) · [Payments](#payments) · [Security](#security) · [Verification](#verification) · [Release scope](#release-scope)

## Run locally

Install Docker Desktop with Linux containers enabled and wait for its engine to start. From the repository root, run these commands in Windows PowerShell:

```powershell
cd D:\Workspace\EShopSystem
powershell -ExecutionPolicy Bypass -File .\start-demo.ps1
```

The script creates a database password in `.env.demo` on the first run and starts PostgreSQL, the Spring Boot API, and the Next.js storefront. The first build downloads images and dependencies. Keep the existing `.env.demo` when reusing a database volume.

| What to open | Address |
| --- | --- |
| Shop | [localhost:3000](http://localhost:3000) |
| API health | [localhost:8080/actuator/health](http://localhost:8080/actuator/health) |
| Interactive development API docs | [localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |

### Demo accounts

The development profile seeds sample stores, products, and accounts. All accounts below use the local demo password `ChangeMe!12345`.

| Account | Role |
| --- | --- |
| `customer@shopkart.local` | Shopper |
| `vendor@shopkart.local` | Seller of the Arc Desk Lamp |
| `studio@kadevia.local` | Seller of the Coastline Journal |
| `admin@shopkart.local` | Administrator |

### Try a purchase from two stores

1. Search for **Arc Desk Lamp** and **Coastline Journal** and add both to the bag before signing in.
2. Sign in as the demo shopper. Confirm that the guest bag carries over to the account.
3. Open checkout, enter a sample delivery address, and place a **Cash on delivery** order. The order page shows two shipments.
4. In a separate browser profile, sign in as the lamp seller. Open **Seller**, select the shipment, and move it to **Processing**.
5. Return to the shopper’s order and refresh the status. The lamp shipment has advanced and the journal shipment still has its previous status.
6. Sign in as the administrator in another browser profile to inspect the order and both shipments.

## Marketplace workflows

| Role | What they can do |
| --- | --- |
| Visitor | Browse categories, featured products and best sellers. Search by name, brand or description. Filter by category, price, minimum rating or stock. Sort results and build a guest bag. |
| Shopper | Register, sign in and change their password. Merge the guest bag into their account, manage quantities and saved products, enter delivery details, check out in LKR, view order history, track seller shipments, cancel eligible orders and review delivered purchases. |
| Seller applicant | Sign in with a customer account and submit a store name and description from the Seller workspace. View the application state and revise a rejected application. |
| Approved seller | Sign in again after approval to activate seller access. Create and edit listings with a name, description, image URL, category, price, stock level and availability. View assigned shipments, enter a tracking number, advance permitted states or cancel an eligible shipment. |
| Administrator | Approve or reject applications, suspend active stores and reinstate them. Inspect orders, advance individual shipments and review payment records. Admin API endpoints also manage catalogs and banners, moderate reviews, and list users and newsletter subscribers. |

An application starts as **Pending**. Approval activates the store and grants seller access. Suspension hides the store’s listings and revokes access to seller operations. Ownership checks restrict listings and shipment data to the responsible seller.

A typical shipment progresses from **Confirmed** through **Processing** and **Shipped** to **Delivered**. The backend validates transitions. A shopper sees each shipment under the original purchase, with tracking information when a seller supplies it.

Newsletter signup uses double opt-in with confirmation and unsubscribe links. Development and production email behavior depend on the configured sender.

## Architecture

Kadevia uses three tiers. Next.js renders the storefront and provides a same-origin backend-for-frontend (BFF). One modular Spring Boot application owns the business rules and the REST API. PostgreSQL persists the marketplace data.

```mermaid
flowchart LR
    Browser[Browser] --> Web["Next.js storefront and BFF"]
    Web --> API["Spring Boot API"]
    API --> DB[(PostgreSQL)]
    Browser --> PayHere["PayHere hosted checkout"]
    PayHere -->|Payment notification| API
```

The browser uses `/api/shop` for authenticated requests. The BFF reads session cookies, forwards the access token to the API and handles session responses. The API exposes versioned routes under `/api/v1`. Controllers validate transport data, services enforce business rules and transaction boundaries, and repositories execute parameterized SQL.

| Layer | Technologies |
| --- | --- |
| Storefront | Next.js App Router, React, TypeScript, Tailwind CSS, custom CSS and Lucide icons |
| Application | Java 21, Spring Boot, Spring MVC, Jakarta Bean Validation, Spring Security, OAuth2 Resource Server and JOSE |
| Persistence | PostgreSQL 16 in the demo, Spring JDBC `JdbcClient`, Flyway, HikariCP |
| Payments | PayHere Checkout API, cash on delivery and a development-only simulator |
| Operations | Docker Compose, Spring Boot Actuator, Micrometer and Prometheus endpoint, structured logging |
| Build and quality | Maven, npm, ESLint, JUnit, Spring Security Test, Testcontainers support, GitHub Actions, CodeQL and Dependabot |
| API documentation | OpenAPI and Swagger UI through springdoc |

### Data and checkout consistency

- Flyway creates the relational schema and indexes on startup. PostgreSQL stores accounts and roles, stores, categories, products, carts, orders, shipments, payment records, reviews, wishlists, newsletter subscriptions, and authentication and idempotency records. The Docker volume preserves data across restarts.
- The backend calculates prices and totals using the catalog, then snapshots purchase-time prices on the order. Checkout reserves stock atomically and writes the order and its seller shipments in one transaction. Database constraints and optimistic locking protect concurrent changes.
- Checkout sends an `Idempotency-Key`. When a request may have succeeded but its response was lost, the browser retains the pending request and key so a retry can recover the original order. The same key identifies that purchase attempt.
- An expiry job cancels unpaid orders after the configured timeout and releases reserved stock. Scheduled cleanup removes expired refresh tokens and old idempotency records.

### API surface

| Route group | Responsibility |
| --- | --- |
| `/products`, `/categories`, `/banners`, `/stores` | Public catalog and active store information |
| `/auth`, `/users/me` | Registration, sign-in, session refresh, logout, profile and password change |
| `/cart`, `/wishlist`, `/reviews`, `/newsletter` | Bag merging and updates, saved products, reviews and newsletter actions |
| `/orders`, `/payments` | Order placement and cancellation, order and shipment detail, signed payment checkout and gateway notification |
| `/vendor`, `/admin` | Store onboarding, seller listings, scoped fulfillment and platform oversight |

Paths in the table are relative to `/api/v1`. Product review creation and listing also have routes under `/products/{id}/reviews`. [API reference and payloads](backend/docs/API.md)

## Payments

### Local payment demonstration

Choose **Pay online**, place the order, and click **Continue to payment → Simulate successful payment (demo)**. The development simulator exercises the payment confirmation flow and moves the order from **Pending payment** to **Confirmed**. This flow uses demo credentials and charges no money.

### PayHere hosted sandbox

Use a sandbox merchant ID and the merchant secret for your integration. Keep the existing `POSTGRES_PASSWORD` in `.env.demo` and add these settings:

```dotenv
APP_PAYHERE_MERCHANT_ID=YOUR_SANDBOX_MERCHANT_ID
APP_PAYHERE_MERCHANT_SECRET=YOUR_SANDBOX_MERCHANT_SECRET
APP_PAYHERE_NOTIFY_URL=https://YOUR_PUBLIC_API/api/v1/payments/payhere/notify
```

Recreate the backend to apply the settings:

```powershell
docker compose --env-file .env.demo -f compose.dev.yml up -d --force-recreate --wait api
```

With the sandbox credentials configured, **Continue to payment** redirects to PayHere’s hosted sandbox checkout. PayHere posts the result to the public notification URL. A localhost notification URL is reachable only on your machine. The return and cancel URLs tell the browser where to go afterwards. The server notification determines the order’s payment state. [PayHere Checkout API](https://support.payhere.lk/api-&-mobile-sdk/checkout-api)

The backend signs checkout parameters and verifies the notification signature, merchant ID, amount and currency. It handles repeated notifications and flags late payments for review. Kadevia v1.0.0 verified the local simulation. The hosted sandbox flow still needs an end-to-end test with merchant credentials and a reachable callback.

## Security

| Area | Controls |
| --- | --- |
| Authentication | BCrypt password hashing, generic login failures, lockout after repeated failures and rate limiting. |
| Sessions | Short-lived HS256 JWT access tokens, hashed single-use refresh tokens, refresh rotation, reuse detection and per-user token versioning for revocation. |
| Browser requests | `HttpOnly` and `SameSite=Lax` cookies, `Secure` cookies over HTTPS, and origin checks for state-changing BFF requests. |
| Permissions | Server-assigned roles, route and method authorization, active-store checks and object ownership enforcement. Seller responses limit customer data to fulfillment needs. |
| Input | Bean Validation, parameterized SQL, allowlisted query options and validated catalog URLs. |
| Configuration | Environment-based credentials, fail-fast production checks, and a PostgreSQL container with no published host port in the demo. |

Centralized exception handling produces RFC 7807 Problem Details with stable error codes, correlation IDs and field-level validation where applicable. Unexpected failures return a generic response. Correlation IDs connect API responses to request logs. The UI distinguishes loading, unavailable and empty data and supports retries for recoverable errors.

## Operations and troubleshooting

```powershell
docker compose --env-file .env.demo -f compose.dev.yml ps -a
docker compose --env-file .env.demo -f compose.dev.yml logs --tail=100 api web postgres
docker compose --env-file .env.demo -f compose.dev.yml stop
```

Run the start script again to resume. Stopping containers preserves the database volume.

| Symptom | Check |
| --- | --- |
| Docker reports an engine connection error | Open Docker Desktop, wait for the Linux engine and run the start script again. |
| Docker cannot pull an image | Inspect the first Compose error. A registry timeout can occur before any Kadevia service starts. |
| Storefront or API port is already in use | Check for another process on port 3000 or 8080. |
| API is unhealthy | Check API and PostgreSQL logs, including database authentication and Flyway errors. |
| Payment still opens the simulator | Check that `.env.demo` contains your sandbox credentials and recreate the API container. |
| PayHere returns to the shop but payment stays pending | Check that the public notification URL routes to the API and inspect the payment audit logs with the order reference. |

Actuator exposes health endpoints. The configured Prometheus endpoint reports runtime and business metrics, and audit logs record security, order and payment events. For production, configure HTTPS, environment-specific secrets, admin bootstrap, PostgreSQL backups and monitoring. Serve only intended endpoints publicly and disable development accounts, Swagger UI and the simulator. [Operations guide](backend/docs/OPERATIONS.md) · [Security guide](backend/docs/SECURITY.md)

## Verification

| Check | v1.0.0 result |
| --- | --- |
| Frontend lint and production build | Passed |
| Backend Maven verification against PostgreSQL | 159 tests passed |
| End-to-end marketplace smoke check | Passed for cookie-based sign-in, guest bag merge, idempotent order creation, split cash-on-delivery checkout, seller isolation, admin access and simulated payment confirmation |
| PayHere hosted sandbox | Integration implemented. Full merchant-account test pending. |

For local development, use Java 21 with the Maven Wrapper for the backend and Node.js 22 for the frontend:

```powershell
cd backend
.\mvnw.cmd verify
cd ..\frontend
npm ci
npm run lint
npm run build
```

The full PostgreSQL CI job supplies the `dev,postgres` profiles and database connection variables. Run the smoke script from the repository root with Node.js 22 against a **disposable seeded local demo**. It creates test orders and changes a shipment’s status.

```powershell
node .\scripts\smoke-marketplace.mjs
```

GitHub Actions defines backend test jobs, a PostgreSQL verification job, frontend lint and build checks, and a Docker image build. CodeQL provides static analysis and Dependabot tracks dependency updates.

## Repository map

| Path | Contents |
| --- | --- |
| `frontend/app/` | Storefront, account, checkout, seller and administrator interfaces, plus the BFF |
| `backend/src/main/java/backend/` | REST controllers, domain services, security, repositories and observability |
| `backend/src/main/resources/db/migration/` | Versioned PostgreSQL migrations |
| `backend/src/test/` | Backend unit and integration tests |
| `backend/docs/` | API contracts, architectural decisions, security and operations guides |
| `scripts/` | Marketplace smoke check |
| `.github/` | CI, static analysis and dependency update configuration |
| `compose.dev.yml`, `start-demo.ps1` | Local stack and Windows launcher |

## Release scope

This first release supports shopping, seller onboarding and inventory, checkout, independent fulfillment, and platform oversight. Hosted sandbox verification, automated refunds, seller payouts, password recovery and multi-factor authentication remain outside the verified v1.0.0 flow. The demo is intended for local use. A public deployment needs its own production configuration and operational checks.

## Author, contributions and license

Created and maintained by **Achintha Sewmina Gamage**, Computer Science undergraduate at the University of Kelaniya, Sri Lanka. [GitHub profile](https://github.com/Sewmina-as)

See [CONTRIBUTING.md](CONTRIBUTING.md) for local checks, issue reports and pull requests. Kadevia’s original software and documentation are released under the [MIT License](LICENSE). Third-party dependencies retain their own licenses.

