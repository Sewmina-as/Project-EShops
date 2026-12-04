# Kadevia Marketplace

Kadevia is a multi-seller shopping prototype for Sri Lanka. Shoppers browse products and place orders in Sri Lankan rupees (LKR). Each seller manages their part of an order, and administrators oversee stores and payments.

**New here?** Follow the Windows quick start, open the shop and try the sample purchase. Docker Desktop runs the three services together, so you can try the demo without installing Java, Node.js or PostgreSQL separately.

| I want to… | Go to |
| --- | --- |
| Run the shop on my laptop | [Start on Windows](#start-on-windows-with-docker-desktop) |
| Understand the screens and user roles | [Walk through the storefront](#walk-through-the-storefront) |
| Try the customer, seller and admin accounts | [Try a complete purchase](#try-a-complete-purchase) |
| Learn where the products come from | [How the project fits together](#how-the-project-fits-together) |
| Work on the code outside Docker | [Run against your own PostgreSQL](#run-against-your-own-postgresql) |
| Connect the payment provider | [PayHere sandbox](#payhere-sandbox) |
| Check a release or diagnose startup | [Verification](#verification) · [Troubleshooting](#recover-from-startup-problems) |
| Prepare a real deployment | [Public deployment](#public-deployment) · [Remaining work](#what-remains-before-a-public-launch) |

## Start on Windows with Docker Desktop

1. Start with the full project. If you received Kadevia-Design.zip, extract its contents **over the existing project root** and allow replacement. You should see backend, frontend, start-demo.ps1 and compose.dev.yml in the same folder. The design update alone is not a standalone project.
2. Start Docker Desktop using Linux containers. Free ports 3000 and 8080.
3. Open PowerShell in the extracted folder and run:

```powershell
powershell -ExecutionPolicy Bypass -File .\start-demo.ps1
```

The script generates a database password in the ignored .env.demo file on first use. It builds and starts the storefront, API and PostgreSQL. Open http://localhost:3000. API health is at http://localhost:8080/actuator/health and the development API explorer is at http://localhost:8080/swagger-ui.html.

```powershell
docker compose --env-file .env.demo -f compose.dev.yml ps
docker compose --env-file .env.demo -f compose.dev.yml logs --tail=80 api
docker compose --env-file .env.demo -f compose.dev.yml stop
```

Run the start script again to resume. Keep .env.demo and the kadevia_orders_db volume. Deleting the volume deletes the saved shop data. The demo creates a separate database from any previous installation. Records from a terminated in-memory process cannot be recovered from PostgreSQL.

### Everyday commands

Run these in the project root. The examples assume D:\Workspace\EShopSystem. For the first run, always use the start script so it can create .env.demo.

```powershell
cd D:\Workspace\EShopSystem
# See which services are running, including stopped containers
docker compose --env-file .env.demo -f compose.dev.yml ps -a

# Check the API and read one product
(Invoke-RestMethod 'http://localhost:8080/actuator/health').status
(Invoke-RestMethod 'http://localhost:8080/api/v1/products?size=1').items

# Rebuild the storefront after applying a design update
docker compose --env-file .env.demo -f compose.dev.yml up -d --build --wait web

# Stop after using the shop. Resume with the start script.
docker compose --env-file .env.demo -f compose.dev.yml stop
```

A healthy API returns **UP**. Open [the shop](http://localhost:3000) in your browser. Your database volume holds the saved shop records. Keep both the volume and the generated .env.demo file.


## Walk through the storefront

| Role | Route | What to verify |
| --- | --- | --- |
| Visitor | /, /search, /category/{slug} | Open the desk collection, search a product, sort by price, apply In stock only and follow a result. Filters stay in the URL across pagination. |
| Customer | /product/{id}, /cart, /checkout | Select products, adjust quantities, review the total and place the order. Use two stores to demonstrate separate shipments. |
| Customer | /orders, /orders/{id}, /wishlist, /settings | Check purchase history, delivery progress, saved items and account controls. |
| Seller | /seller | Apply for a store, then use an approved vendor account to manage inventory and fulfil orders. |
| Administrator | /admin | Review stores, change their status, inspect order shipments and look up payment status. |
| Newsletter subscriber | Storefront signup and confirmation link | Submit an email address and complete the token-based confirmation. Development delivery links appear in the API log. |

## Try a complete purchase

A fresh development database receives 31 base catalog products plus four products across two seller stores. Demo sign-ins use the password **ChangeMe!12345**.

| Account | What to try |
| --- | --- |
| customer@shopkart.local | Add Arc Desk Lamp and Coastline Journal, sign in, and place a cash-on-delivery order. Order details show two shipments. |
| vendor@shopkart.local | Open Seller, select the order, check the delivery address, and advance the lamp shipment to processing. |
| studio@kadevia.local | Open Seller to manage the journal shipment independently. |
| admin@shopkart.local | Review store applications, orders and payments under Admin. |

A shopper can also save products, review delivered purchases and apply for a seller account. Signing in merges the guest cart with the saved cart. For an overlapping product, the higher quantity wins, so retrying a merge preserves the quantity. Checkout stores its idempotency key and request in the current tab until the server confirms the result. Reusing that request recovers the original order after a lost response.

### First order in five minutes

1. Open **Shop all**, search for **Arc Desk Lamp**, open the product and choose **Add to bag**. Repeat with **Coastline Journal** to create a two-seller example.
2. Open the bag icon, check quantities, sign in as the demo customer listed below, and continue to checkout.
3. Enter a sample delivery address and select **Cash on delivery**. This exercises the complete shopping flow without external payment credentials.
4. Choose **Place order**. Open the order details and check the items, total and separate shipments. The top navigation links back to your orders.
5. Use a separate browser profile or sign out before signing in as each seller. Advance one shipment and reopen the customer order to compare statuses. The admin account can inspect the order and payment records.

The homepage uses generated campaign photography and illustrative images for selected seeded demo items. Product names, prices, promotions, availability, counts and seller information are read from the API. The image mapping in frontend/app/lib/merchandising.ts matches specific original demo URLs so a seller-supplied replacement URL takes precedence. Use actual supplier photography for a live catalog.

## How the project fits together

A visitor can browse the market without an account. Signing in connects a saved cart, wishlist and order history to a customer. Vendors manage their own inventory and shipments. Administrators approve stores and oversee orders and payments. The demonstration uses Sri Lankan rupees (LKR).

| Directory | What runs there | Where to start reading |
| --- | --- | --- |
| frontend | Next.js App Router storefront and same-origin API proxy | frontend/app/page.tsx for the homepage, frontend/app/components/catalog.tsx for browsing, frontend/app/api for the proxy |
| backend | Spring Boot REST API, Java 21, Maven | backend/src/main/java/backend/controller for endpoints, service for business rules, repository/jdbc for PostgreSQL access |
| backend/src/main/resources/db/migration | Flyway SQL migrations | V1 establishes the starting schema. V2 adds indexes. Add new numbered migrations for subsequent schema changes. |
| scripts | End-to-end HTTP smoke scenario | scripts/smoke-marketplace.mjs |
| .github/workflows | Repository automation | ci.yml and codeql.yml |
| aiservices | Separate Python dependency setup | The root demo Compose file starts three services. It does not launch a recommendation service. |

### Where the data comes from

1. On startup the API connects to PostgreSQL and Flyway applies pending migrations.
2. In development, DevCatalogSeeder supplies the base catalog and DevDataSeeder provisions demo users, stores and seller inventory. The product photographs bundled in frontend/public are assets. Names, prices, availability and seller identities come from product records.
3. The homepage requests featured products, best sellers and categories separately. Search and category pages ask the API to sort, filter and paginate results before returning them.
4. The browser sends account and shopping requests through the storefront proxy. The API applies authorization and writes persistent records in PostgreSQL. An anonymous cart can be prepared before sign-in.
5. Checkout creates an order with seller-specific shipments. The payment method determines whether confirmation happens through cash-on-delivery checkout or a payment notification. Sellers progress their own shipments and the buyer follows the result in order history.

### Which address belongs where?

| Caller | Destination in the Docker demo |
| --- | --- |
| Browser on your laptop | Storefront at http://localhost:3000 and API health at http://localhost:8080/actuator/health |
| Next.js container | API at http://api:8080 on the private Compose network |
| Spring container | PostgreSQL at postgres:5432, database shopkart |
| IntelliJ or Maven on Windows | A separately configured PostgreSQL listener such as localhost:5432. The root Compose file keeps its database port internal. |

### What happens when you click Place order?

1. The checkout form sends the shipping address and payment method through the Next.js proxy. Its idempotency key identifies this single checkout attempt across retries.
2. Spring checks the session and cart, processes the order and persists the result in PostgreSQL. The customer can return to order history to see the outcome.
3. Cash on delivery follows the fulfillment flow. Online payment creates a pending order and either uses the development simulator or hands off to PayHere, depending on configuration.
4. The payment notification and browser return have different jobs. The notification updates the order after server-side verification. The return page shows the recorded status to the shopper.

**Terms used in this guide.** An API is the interface the storefront uses to request or change data. A container runs one service. Compose runs the containers together. A volume stores database files between restarts. A migration is a versioned change to the database schema. A seed is sample data inserted into a development database.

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

## Recover from startup problems

Run these commands in PowerShell from the repository root after the demo script has created .env.demo.

| Symptom | Next action |
| --- | --- |
| Docker times out pulling postgres:16-alpine | Run docker pull postgres:16-alpine to isolate the registry download, then retry the launcher once it succeeds. |
| The frontend fails at npm ci | Start the API independently with the command below. Rebuild only web with plain build output to see the failing package or network request. |
| PostgreSQL asks for a SCRAM password | A locally launched JVM needs SPRING_DATASOURCE_PASSWORD for its own database login. Compose injects the password into the api container. |
| Local Maven tests report missing classes after replacing files | In backend run .\mvnw.cmd clean verify to clear stale compiled output. Run the startup command separately afterward. |
| Port 3000 or 8080 is occupied | Identify the process with Get-NetTCPConnection -State Listen -LocalPort 3000,8080 before stopping an existing development server. |
| Browser opens but the catalog is unavailable | Check API health, then the products endpoint. Inspect the api logs if a dependency fails. |

```powershell
docker compose --env-file .env.demo -f compose.dev.yml up -d --build --wait api
(Invoke-RestMethod http://localhost:8080/actuator/health).status
(Invoke-RestMethod 'http://localhost:8080/api/v1/products?size=1').items
docker compose --progress plain --env-file .env.demo -f compose.dev.yml build web
docker compose --env-file .env.demo -f compose.dev.yml up -d --wait web
```

## Public deployment

Use a separate production database and the prod profile. Development seeds public demo credentials. Configure the mandatory JWT secret, exact allowed origins, HTTPS frontend and gateway URLs, PostgreSQL credentials and first-admin provisioning. Set BACKEND_API_URL on the storefront server and PUBLIC_ORIGIN to the external HTTPS origin. The browser uses HTTP-only cookies through the same-origin API proxy. Terminate TLS at a trusted ingress and keep the internal API private except for intentional public routes. If enabling forwarded IPs, the ingress must remove client-supplied copies and set a verified single-address header. Configure TRUSTED_CLIENT_IP_HEADER on Next.js and trust only the internal proxy on the API. Otherwise IP throttling can group storefront traffic under its proxy address.

Production newsletter delivery supports Resend. Set APP_EMAIL_ENABLED=true, APP_EMAIL_API_KEY and APP_EMAIL_FROM to a verified sender. Without configured delivery the endpoint reports unavailability. Development logs email links for local testing.

Before collecting real payments, verify a hosted sandbox success, cancellation and delayed notification with your merchant account. Verify email delivery to an actual mailbox, production backup restoration, monitoring and support procedures. Those external checks require your deployment and provider access.

[Backend API](backend/docs/API.md) · [Security](backend/docs/SECURITY.md) · [Operations and backup](backend/docs/OPERATIONS.md) · [Architecture decisions](backend/docs/DECISIONS.md) · [PayHere checkout documentation](https://support.payhere.lk/api-&-mobile-sdk/checkout-api)

## Keep data and diagnose failures

The Compose demo stores database files in the kadevia_orders_db volume. Stopping the containers preserves the volume. Keep a separate backup before upgrading a database you care about. Never run a smoke scenario or the PostgreSQL test suite against customer data.

For a local demo backup, run these commands in the project root with PostgreSQL running. The archive is produced inside the container before it is copied to Windows, which avoids binary redirection problems in older PowerShell versions.

```powershell
docker compose --env-file .env.demo -f compose.dev.yml exec -T postgres pg_dump -U shopkart -d shopkart -Fc -f /tmp/kadevia-demo.dump
docker compose --env-file .env.demo -f compose.dev.yml cp postgres:/tmp/kadevia-demo.dump ./kadevia-demo.dump
```

Keep the archive private. Use a separate empty database for a restore rehearsal before relying on a backup. See [operations and backup](backend/docs/OPERATIONS.md) for the backend runbook.

### Trace one request

Browser requests for account and shopping actions use the same-origin proxy under /api/shop. Next.js forwards them to Spring endpoints under /api/v1. Public catalog reads during server rendering can call Spring directly. The backend reports structured errors and logs a request identifier. When reporting a failure, record the action, time, HTTP status, error code and trace identifier if available. Omit cookies, database passwords and merchant secrets.

| Question | Reference |
| --- | --- |
| What endpoints and request types exist? | [API guide](backend/docs/API.md) and the running development Swagger UI |
| How do roles, sessions and request protections work? | [Security guide](backend/docs/SECURITY.md) |
| Why were architectural decisions made? | [Decision log](backend/docs/DECISIONS.md). Earlier entries describe the evolution of the project. The quick start above describes the current stack. |

## What remains before a public launch

| Gap | Current behavior | Completion check |
| --- | --- | --- |
| Forgotten-password recovery | Authenticated users can change a password. A shopper who has lost access has no self-service reset flow. | Complete a single-use, expiring reset through a real test mailbox. |
| Admin catalog editing | The backend exposes management endpoints for products, categories and banners. The admin screen covers stores, orders and payments. | An administrator can create, preview, edit and remove merchandising content from the UI. |
| Returns and refunds | Payment exceptions can require operator review. The shop has no end-to-end customer return and refund workflow. | Follow a return request through approval, settlement and customer-visible history. |
| External integrations | Local payment simulation and development email support demonstrations. | Verify signed sandbox callbacks, delayed notifications and real email delivery in the intended deployment. |
| Operations | Runbooks and automated checks exist. Deployment-specific restore and alerting need an operator exercise. | Restore a backup to a separate database and confirm an alert reaches the responsible person. |

For a demo, verify a multi-store order from checkout through delivery. For a launch, keep a record of the database version, tested commit, sandbox results, restoration exercise and outstanding support tasks.
