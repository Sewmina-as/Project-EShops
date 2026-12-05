# Kadevia Marketplace

Kadevia is a multi-seller shopping platform for Sri Lanka. In this first release, shoppers can browse products from independent stores, compare prices in Sri Lankan rupees (LKR), and buy from several sellers in one checkout. Each seller fulfills their part of the order, and the customer can track every shipment from one order page.

Built with Next.js, Spring Boot, and PostgreSQL. Maintained by [Achintha Sewmina Gamage (@Sewmina-as)](https://github.com/Sewmina-as).

## Who uses Kadevia?

| Role | What you can do |
| --- | --- |
| Shopper | Search the catalog, sort by price or rating, filter for available stock, save favorites, place orders, and review delivered purchases. |
| Seller | Apply to open a store, manage inventory, and update the delivery status of your store’s shipments. |
| Administrator | Review store applications, manage store status, and inspect orders, shipments, and payment records. |

## Run the shop locally

Start Docker Desktop in Linux container mode. Open PowerShell in the project folder containing `start-demo.ps1` and run:

```powershell
powershell -ExecutionPolicy Bypass -File .\start-demo.ps1
```

The script starts the storefront, API, and PostgreSQL database. The first run downloads dependencies and creates a local database password in `.env.demo`. When startup finishes, open [Kadevia](http://localhost:3000). You can also check [API health](http://localhost:8080/actuator/health) or explore the [development API documentation](http://localhost:8080/swagger-ui.html).

## Try a two-store purchase

The development shop includes sample products and four accounts. Each demo account uses the password `ChangeMe!12345`.

| Account | Role |
| --- | --- |
| `customer@shopkart.local` | Customer |
| `vendor@shopkart.local` | Seller of the Arc Desk Lamp |
| `studio@kadevia.local` | Seller of the Coastline Journal |
| `admin@shopkart.local` | Administrator |

1. Search for **Arc Desk Lamp** and add it to your bag. Do the same for **Coastline Journal**.
2. Open the bag and sign in as the customer. Items added before sign-in carry over to your account.
3. Enter a sample delivery address, choose **Cash on delivery**, and place the order. Open its details to see a separate shipment for each seller.
4. In a separate browser profile, sign in as the lamp seller. Open **Seller** and advance the lamp shipment to processing. Refresh the customer’s order page to see the lamp progress independently of the journal.

## How it works

The **Next.js storefront** displays the catalog and sends shopping actions to a **Java 21 Spring Boot API**. The API checks permissions, manages stock, and records purchases in **PostgreSQL**. Checkout uses an idempotency key so a retry after a lost response can recover the original order.

On startup, **Flyway** applies the database schema. Development seeders add the sample catalog, stores, and accounts. After that, the storefront reads prices and availability through the API. Docker keeps the database in a persistent volume, so stopping the shop preserves your orders and inventory.

**Payments.** Cash on delivery works locally. Online checkout supports a development simulation and a PayHere sandbox integration. To exercise PayHere itself, configure sandbox merchant credentials and a publicly reachable HTTPS notification endpoint. The backend verifies the gateway notification before confirming payment.

## Project guide

| Location | Contents |
| --- | --- |
| `frontend/app/` | Storefront pages, account screens, shopping bag, checkout, and seller and admin dashboards |
| `backend/src/main/java/backend/` | API controllers, business rules, authorization, and database access |
| `backend/src/main/resources/db/migration/` | Versioned PostgreSQL schema changes |
| `scripts/smoke-marketplace.mjs` | End-to-end checks against a running development shop |

For development and deployment details, see the [API guide](backend/docs/API.md), [security guide](backend/docs/SECURITY.md), and [operations guide](backend/docs/OPERATIONS.md).

To stop the local shop, run the following command from the project folder. To resume, run the start script again.

```powershell
docker compose --env-file .env.demo -f compose.dev.yml stop
```

## Contributing

For local checks, bug reports, and pull requests, see [Contributing](CONTRIBUTING.md).

## Author and license

Achintha Sewmina Gamage is a computer science undergraduate at the University of Kelaniya, Sri Lanka. [GitHub profile](https://github.com/Sewmina-as)

Kadevia’s original software and documentation are available under the [MIT License](LICENSE). Third-party dependencies retain their respective licenses.