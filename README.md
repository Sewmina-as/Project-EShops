# ShopKart · EShopSystem

ShopKart pairs a Next.js storefront with a Java 21 Spring Boot marketplace API. PostgreSQL stores production data. The development profile can run with seeded in-memory repositories. The tracked `aiservices` directory contains a dependency list and has no application entry point.

## Run locally

Use two PowerShell terminals from the repository root. Install Java 21 and Node.js 22 with npm before starting.

**API**

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The default development API serves sample products at `http://localhost:8080/api/v1/products`. Check `/actuator/health` for service health and `/swagger-ui.html` for the interactive API. In-memory data lasts for one process. The backend guide covers the PostgreSQL profile, Flyway migrations, environment variables and Docker startup. [Backend setup](backend/README.md)

**Storefront**

```powershell
cd frontend
npm ci
$env:NEXT_PUBLIC_API_URL = "http://localhost:8080"
npm run dev
```

Open `http://localhost:3000`. Set the public API origin before building the production frontend. Login and newsletter submission use the API. The homepage still displays fixture products. The cart holds its items in React state and resets on reload.

## How a purchase works in the API

1. The authenticated customer adds products to `/api/v1/cart/items`. The server calculates prices and shipping when placing the order.
2. The client submits `POST /api/v1/orders` with an `Idempotency-Key`. Reuse the same key for retries of that checkout. PostgreSQL commits stock reservation, order creation, cart cleanup and the completed idempotency record together.
3. For an online order the client requests a signed checkout form from `POST /api/v1/payments/orders/{id}/checkout`. The backend verifies the gateway notification before confirming payment.
4. In PostgreSQL, checkout initiation and payment notifications lock the same order row. This also serializes the first notification, when there is no payment row to lock. The transaction includes the order transition and payment write. A chargeback remains visible when an older success notification for that attempt arrives. Late payments on cancelled orders are flagged for manual refund review.
5. Vendors manage their shipments. Order version checks protect concurrent status changes. Store approval, suspension or rejection now commits the status and related access changes in one PostgreSQL transaction.

Consult the [API reference](backend/docs/API.md), [security guide](backend/docs/SECURITY.md), [engineering decisions](backend/docs/DECISIONS.md) and [operations guide](backend/docs/OPERATIONS.md).

## Errors and support

The API returns problem details. Use the HTTP status and machine-readable `code` when choosing UI behavior. Use `detail` for the message and `errors` for an array of field/message pairs. The `traceId` connects a report to server logs. Redact authorization headers, passwords, gateway signatures and emailed tokens from support tickets.

A newsletter signup returns HTTP 202. Only a subsequent confirmation activates the address. Development logs the email so the links can be tried locally. The frontend confirmation and unsubscribe pages submit only after a button press. Production email delivery still requires an implementation of `EmailSender`.

## Verify changes

Run `.\mvnw.cmd verify` from `backend`. Run `npm run lint` and `npm run build` from `frontend`. The repository-level CI also exercises the PostgreSQL profile and Docker build. Database-specific tests can use Testcontainers. To use an explicitly provisioned disposable database, set `ESHOP_TEST_DATABASE=true`, `SPRING_PROFILES_ACTIVE=dev,postgres` and the three `SPRING_DATASOURCE_*` connection variables as shown in the CI workflow. Tests create users, orders and inventory.

## Remaining release milestones

| Priority | Gap in the current implementation | Completion check |
| --- | --- | --- |
| 1 | The header links to a missing cart route. Orders and wishlist links also lack pages. The guest cart disappears on reload. | A customer can reload a cart, sign in, merge it once, check out, retry a timed-out submission and reopen the same order from order history. |
| 2 | Homepage products are fixtures. Search and category pages silently substitute fixture data after API errors. A failed related-products request can also replace a valid product detail. | Use live product IDs and distinguish empty results, a missing product and temporary API failure. A related-products outage leaves the main product available. |
| 3 | The browser persists access and refresh tokens in local storage. Browser session renewal and revocation need an end-to-end design. | Choose a same-origin server session or backend-for-frontend, protect refresh credentials with HTTP-only cookies, and test expiry, CSRF protection, logout and concurrent refreshes. |
| 4 | Production email is a no-op. Refunds and chargebacks require manual handling. | Deliver confirmation through a staging mailbox, exercise sandbox gateway callbacks and reconcile an expired paid order to a recorded refund decision. |
| 5 | Server APIs cover vendor and admin work beyond the five original storefront pages. | Demonstrate vendor fulfillment, admin moderation and payment review using separate accounts. Verify ownership and forbidden responses through the UI. |
| 6 | Release evidence still needs browser journeys, deployment checks and operational recovery. | Run CI on the remote branch, smoke-test the deployed frontend/API pair, restore a backup into an isolated database and confirm support can trace a failed order. |

A useful first end-to-end acceptance scenario is one customer purchasing one real catalog product with cash on delivery. It exercises identity, cart ownership, prices, stock, order creation and order history before adding the payment gateway to the browser flow.
