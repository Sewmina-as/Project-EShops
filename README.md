# Kadevia Marketplace

Kadevia is a runnable multi-seller marketplace for Sri Lanka. The Next.js storefront talks to a Java 21 Spring Boot API. PostgreSQL holds customer accounts, product inventory, carts, orders, shipment history, sessions and payment attempts. Flyway applies the schema when the API starts. The runtime fails to start if its database is unreachable.

## Start on Windows with Docker Desktop

1. Extract the full source into a fresh folder, for example D:\Workspace\Kadevia. Keep the earlier checkout and any private configuration separately.
2. Start Docker Desktop using Linux containers. Free ports 3000 and 8080.
3. Open PowerShell in the extracted folder and run:

```powershell
.\start-demo.ps1
```

The script generates a database password in the ignored .env.demo file on first use. It builds and starts the storefront, API and PostgreSQL. Open http://localhost:3000. API health is at http://localhost:8080/actuator/health and the development API explorer is at http://localhost:8080/swagger-ui.html.

```powershell
docker compose --env-file .env.demo -f compose.dev.yml ps
docker compose --env-file .env.demo -f compose.dev.yml logs --tail=80 api
docker compose --env-file .env.demo -f compose.dev.yml stop
```

Run the start script again to resume. Keep .env.demo and the kadevia_orders_db volume. Deleting the volume deletes the saved shop data. The demo creates a separate database from any previous installation. Records from a terminated in-memory process cannot be recovered from PostgreSQL.

## Run against your own PostgreSQL

Create an empty database named shopkart owned by a dedicated login. Use that login in the following commands. For an existing compatible EShopSystem PostgreSQL database, back it up and verify the upgrade on a restored copy first. Existing data and demo products may differ from a fresh install.

```powershell
cd backend
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/shopkart"
$env:SPRING_DATASOURCE_USERNAME = "shopkart"
$env:SPRING_DATASOURCE_PASSWORD = Read-Host "Database password" -MaskInput
.\mvnw.cmd spring-boot:run
```

The masked prompt requires PowerShell 7. In a second terminal, from the project root, run:

```powershell
cd frontend
npm ci
$env:BACKEND_API_URL = "http://localhost:8080"
$env:PUBLIC_ORIGIN = "http://localhost:3000"
npm run dev
```

## Try a complete purchase

A fresh development database receives 31 base catalog products plus four products across two seller stores. Demo sign-ins use the password **ChangeMe!12345**.

| Account | What to try |
| --- | --- |
| customer@shopkart.local | Add Arc Desk Lamp and Coastline Journal, sign in, and place a cash-on-delivery order. Order details show two shipments. |
| vendor@shopkart.local | Open Seller, select the order, check the delivery address, and advance the lamp shipment to processing. |
| studio@kadevia.local | Open Seller to manage the journal shipment independently. |
| admin@shopkart.local | Review store applications, orders and payments under Admin. |

A shopper can also save products, review delivered purchases and apply for a seller account. Signing in merges the guest cart with the saved cart. For an overlapping product, the higher quantity wins, so retrying a merge preserves the quantity. Checkout stores its idempotency key and request in the current tab until the server confirms the result. Reusing that request recovers the original order after a lost response.

## PayHere sandbox

Online checkout creates a pending order. The development defaults show a clearly labeled payment simulation. To test the external sandbox, obtain sandbox credentials for your approved domain and configure these backend variables. For the local Compose stack, append them to .env.demo, then rerun the start script.

| Variable | Value |
| --- | --- |
| APP_PAYHERE_MERCHANT_ID | Your PayHere sandbox merchant ID |
| APP_PAYHERE_MERCHANT_SECRET | The secret for the sandbox domain, on the backend only |
| APP_PAYHERE_NOTIFY_URL | A publicly reachable HTTPS API URL ending in /api/v1/payments/payhere/notify |
| APP_PAYHERE_RETURN_URL | Your storefront URL ending in /orders/payment/return |
| APP_PAYHERE_CANCEL_URL | Your storefront URL ending in /orders/payment/cancel |
| APP_PAYHERE_SANDBOX | true for a staging deployment using the prod profile. Development always uses sandbox checkout. |

When using an external storefront origin, configure PUBLIC_ORIGIN to its exact HTTPS origin. The local Compose configuration uses localhost. Keep the demo stack private and route only the required notification endpoint for a local callback test.

The gateway receives a signed form. The browser return page reads the latest order state from the API. Only a verified notification can confirm payment. PostgreSQL serializes competing payment updates for an order, including the first payment attempt. Chargebacks and payments received after cancellation are recorded for manual review. Refund settlement remains an operator task.

## Verification

Run npm run lint and npm run build in frontend. Run .\mvnw.cmd verify in backend. By default the ordinary API tests use test-only memory settings. Docker-backed database tests run when Docker is available. For the full suite on PostgreSQL, point the Spring datasource variables at a dedicated disposable database, set SPRING_PROFILES_ACTIVE=dev,postgres and ESHOP_TEST_DATABASE=true, and run verify. Tests create and modify records.

With a disposable seeded stack running, execute the HTTP integration scenario from the root:

```powershell
node scripts/smoke-marketplace.mjs
```

It creates a shopper and two orders and checks session cookies, guest-cart merge replay, checkout replay, seller isolation, payment simulation and admin access. It consumes demo stock.

## Public deployment

Use a separate production database and the prod profile. Development seeds public demo credentials. Configure the mandatory JWT secret, exact allowed origins, HTTPS frontend and gateway URLs, PostgreSQL credentials and first-admin provisioning. Set BACKEND_API_URL on the storefront server and PUBLIC_ORIGIN to the external HTTPS origin. The browser uses HTTP-only cookies through the same-origin API proxy. Terminate TLS at a trusted ingress and keep the internal API private except for intentional public routes. If enabling forwarded IPs, the ingress must remove client-supplied copies and set a verified single-address header. Configure TRUSTED_CLIENT_IP_HEADER on Next.js and trust only the internal proxy on the API. Otherwise IP throttling can group storefront traffic under its proxy address.

Production newsletter delivery supports Resend. Set APP_EMAIL_ENABLED=true, APP_EMAIL_API_KEY and APP_EMAIL_FROM to a verified sender. Without configured delivery the endpoint reports unavailability. Development logs email links for local testing.

Before collecting real payments, verify a hosted sandbox success, cancellation and delayed notification with your merchant account. Verify email delivery to an actual mailbox, production backup restoration, monitoring and support procedures. Those external checks require your deployment and provider access.

[Backend API](backend/docs/API.md) · [Security](backend/docs/SECURITY.md) · [Operations and backup](backend/docs/OPERATIONS.md) · [Architecture decisions](backend/docs/DECISIONS.md) · [PayHere checkout documentation](https://support.payhere.lk/api-&-mobile-sdk/checkout-api)
