# Operations guide

How to run, watch and troubleshoot the ShopKart backend. Updated with every phase.

## Running

| How | Command | Notes |
|---|---|---|
| Local, dev profile | `mvn spring-boot:run` | Demo accounts, Swagger, fake PayHere, emails logged to the console |
| Container | `cp .env.example .env`, edit it, `docker compose up --build` | Profile `prod` by default: refuses to start with dev secrets or http URLs |
| Container, quick try | `SPRING_PROFILES_ACTIVE=dev docker compose up --build` | Uses the built-in dev settings |
| Jar | `java -jar target/backend-0.0.1-SNAPSHOT.jar` | Set the environment variables first |

The image is a multi-stage build (Maven build, small JRE runtime), runs as a non-root user, sizes the heap from the container memory limit,
and in compose runs with a read-only filesystem, no Linux capabilities and no privilege escalation.

## Configuration (environment variables)

| Variable | Required in prod | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | yes (`prod`) | Selects prod behaviour: no Swagger, strict CSP, JSON logs, start-up safety checks |
| `APP_JWT_SECRET` | yes | Signs access tokens (>= 32 chars). Rotating it signs everyone out |
| `APP_CORS_ALLOWED_ORIGINS`, `APP_FRONTEND_BASE_URL` | yes | https origins of the storefront |
| `APP_PAYHERE_MERCHANT_ID`, `_MERCHANT_SECRET`, `_NOTIFY_URL`, `_RETURN_URL`, `_CANCEL_URL`, `_SANDBOX` | yes | PayHere (see README) |
| `APP_BOOTSTRAP_ADMIN_EMAIL`, `APP_BOOTSTRAP_ADMIN_PASSWORD` | first start only | Creates the first admin if none exists; remove afterwards |
| `APP_METRICS_USERNAME`, `APP_METRICS_PASSWORD` | no | Prometheus scraper credentials; blank closes the metrics endpoints |
| `SERVER_FORWARD_HEADERS_STRATEGY` | behind a proxy | `native` only when a trusted proxy overwrites `X-Forwarded-For` |
| `PORT` | no | Default 8080 |

Start-up fails fast with one message listing every problem (missing values, development secrets, http URLs, wildcard CORS).

## Health

* `GET /actuator/health` (public): overall status. `/actuator/health/liveness` and `/readiness` for orchestrators.
* The container healthcheck calls `/actuator/health`.
* `GET /actuator/info` (ADMIN): version and build time.

## Metrics (Prometheus)

`GET /actuator/prometheus` needs HTTP Basic with `APP_METRICS_USERNAME` / `APP_METRICS_PASSWORD` (a user JWT does not work). Scrape job:

```yaml
scrape_configs:
  - job_name: shopkart
    metrics_path: /actuator/prometheus
    basic_auth:
      username: <APP_METRICS_USERNAME>
      password: <APP_METRICS_PASSWORD>
    static_configs:
      - targets: ['api:8080']
```

Besides JVM, HTTP and system metrics the shop exports:

| Metric | Tags | Use |
|---|---|---|
| `shopkart_orders_placed_total` | `payment_method` | Order volume |
| `shopkart_orders_status_changes_total` | `status` | Fulfilment flow, cancellations |
| `shopkart_payments_total` | `status` | Payment outcomes (SUCCESS, FAILED, ...) |
| `shopkart_payments_rejected_total` | `reason` (`signature`, `amount`) | **Possible fraud / forged notifications** |
| `shopkart_logins_total` | `result` | Login success and failure |
| `shopkart_account_lockouts_total` | | **Brute-force attempts** |
| `shopkart_rate_limited_total` | `group` | Abuse of auth / newsletter / password endpoints |
| `shopkart_stock_shortfalls_total`, `shopkart_checkout_replays_total` | | Stock pressure, client retries |

Suggested alerts: any increase of `payments_rejected` or `account_lockouts` over 5 minutes; HTTP 5xx rate above 1%; p95 latency above 500 ms;
`orders_placed` dropping to zero during opening hours; liveness failing.

## Logs

* dev: readable text with the correlation id in brackets.
* prod: one JSON (ECS) object per line, including `correlationId`; ship stdout to your log platform.
* The `AUDIT` logger carries security and business events (`event=LOGIN_FAILURE`, `PAYMENT_SIGNATURE_INVALID`, `ORDER_PLACED`, ...). Route it to a separate
  index or retention policy. Search a customer's problem report by the `traceId` shown in the error response.
* Passwords, tokens and card data are never logged; emails are masked; request bodies and query strings are not logged.

## Request limits and timeouts

Inbound: header timeout 10 s, keep-alive 15 s, async 30 s, bodies over 1 MB rejected with 413 (`app.limits.max-request-bytes`). Outbound: connect 3 s, read 10 s.
Keep the reverse proxy's body limit on as well (requests without Content-Length are not limited by the app).

## CI

`.github/workflows/ci.yml` builds, runs every test and builds the Docker image on each push and pull request. `codeql.yml` runs static security analysis weekly and on pull requests.
`dependabot.yml` opens weekly update pull requests for Maven, Docker and the Actions themselves. Failing test reports are uploaded as an artifact.

## Load test

`load-tests/k6-smoke.js` (see the header of the file): browsing and cart traffic at 20 virtual users with thresholds of under 1% errors and p95 under 500 ms.
Run it against the dev profile with the auth rate limit raised.

## Known gaps (tracked for later phases)

Data is in memory (database phase next); rate-limit counters and the unpaid-order job assume one instance; no real email provider; no refunds API.
