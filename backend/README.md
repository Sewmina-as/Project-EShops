# Kadevia API

The Spring Boot API manages product availability, customer accounts, carts, multi-store orders, seller shipments and payment attempts. Java 21 runs the application. Spring JDBC reads and writes PostgreSQL, and Flyway applies the schema at startup.

## Run the development API

The [project README](../README.md) starts the API, storefront and database together. With the development stack running, open the [health endpoint](http://localhost:8080/actuator/health) or the [API explorer](http://localhost:8080/swagger-ui.html).

To run the JVM directly on Windows, first provision a local PostgreSQL database named `shopkart` and a login that owns it. From this directory, in PowerShell 7:

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev,postgres"
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/shopkart"
$env:SPRING_DATASOURCE_USERNAME = "shopkart"
$env:SPRING_DATASOURCE_PASSWORD = Read-Host "Database password" -MaskInput
.\mvnw.cmd spring-boot:run
```

Docker Compose supplies its own database connection settings to the API container. The development seeders provision sample catalog records, demo accounts and stores.

## Checkout and fulfillment

Creating an order records the checkout attempt and associates its items with seller shipments. The client supplies an idempotency key and can replay the original request after a lost response. Sellers access the shipments assigned to their store. Customers follow them from order history.

Cash-on-delivery checkout creates a confirmed order. Online checkout waits for payment confirmation. Development includes a local gateway simulator. Testing the external PayHere sandbox requires your own sandbox merchant credentials and a publicly reachable notification URL.

## Verify

Run `.\mvnw.cmd verify` with Java 21. Ordinary API tests use test-only memory settings by default. To exercise PostgreSQL in the full suite, use a dedicated disposable database, set the datasource variables above, and set `ESHOP_TEST_DATABASE=true` and `SPRING_PROFILES_ACTIVE=dev,postgres` before running verify. Tests write records.

## Technical documentation

- [API reference](docs/API.md)
- [Authentication and authorization](docs/SECURITY.md)
- [Configuration, monitoring and database backups](docs/OPERATIONS.md)
- [Architecture decision record](docs/DECISIONS.md)

