# Security overview

What is protected, how, and what is still open. Review before every production release.

## Assets and main threats

| Asset | Threat | Controls in place | Residual risk |
|---|---|---|---|
| Customer accounts | Password guessing, credential stuffing | BCrypt (delegating encoder), 10+ char policy, lockout after 5 failures, per-IP rate limit, identical errors for all failures, timing equalisation | No MFA, no email verification, no breached-password check |
| Sessions | Token theft, stolen refresh token | 15 min access tokens; refresh tokens single-use, rotated, stored hashed, reuse revokes the family; password change and store suspension revoke refresh **and access** tokens at once (token version) | Tokens in browser storage are exposed to XSS (see frontend notes) |
| Privilege | Role escalation | Roles only set by server code, URL rules plus `@PreAuthorize`, default deny, vendor calls re-check the store is ACTIVE, ownership checks return 404 | Admin accounts are powerful: protect them (strong password, bootstrap variables removed) |
| Orders and stock | Overselling, double orders, price tampering | Server-side cart and prices, atomic stock reservation (`UPDATE ... WHERE stock >= ?` plus `CHECK (stock >= 0)`), idempotency keys (unique key), optimistic locking (`WHERE version = ?`), checkout in one database transaction, frozen price snapshots | Test restores and concurrency on your own infrastructure |
| Payments | Forged notifications, wrong amounts, replays | Signature (constant-time), merchant id, amount and currency checks, duplicate-safe, late payments flagged | MD5 signatures are mandated by PayHere; restrict the notify URL to PayHere IPs at the proxy |
| Personal data | Leakage via API, logs or errors | Minimal vendor view, public reviews show first name + initial only, emails masked in logs, generic 500s, no stack traces, problem+json without internals | No data-export or deletion endpoints yet |
| Availability | Abuse, oversized or slow requests | Rate limits (auth, newsletter, password), 1 MB body limit, timeouts, graceful shutdown | Rate limiter is per instance; no WAF/DDoS layer (use the proxy/CDN) |
| Stored content | Stored XSS, open redirects | URL allow-list (https or site-relative) for images and links, control characters stripped from reviews, plain-text storage | Frontend must keep rendering text escaped |
| Database | SQL injection, data theft, data loss | Only parameterised SQL (dynamic parts such as sort order and filters are built from fixed whitelists, user text only as bound parameters, LIKE wildcards escaped); database port not published in compose; password from environment; Flyway checksum validation | Use a restricted DB user, TLS to the database, encrypted off-site backups (see below) |
| Secrets | Leaks, weak defaults | Env-only secrets, fail-fast validation, production guard rejects dev values and http URLs, `.env` git-ignored | Rotation is manual (see below) |
| Supply chain | Vulnerable dependencies | Dependabot, CodeQL, pinned Boot parent | Add a dependency/SBOM scan in CI if required by policy |

## Pre-release checklist

- [ ] `mvn clean verify` and CI are green; CodeQL has no open high alerts.
- [ ] `SPRING_PROFILES_ACTIVE=prod`; the start-up guard passes with real values (no dev secrets, all URLs https).
- [ ] `APP_JWT_SECRET` and PayHere secret are random, unique to this environment and stored in a secret manager.
- [ ] Bootstrap admin variables removed after the first login; admin password changed.
- [ ] Reverse proxy terminates TLS (HSTS on), sets/overwrites `X-Forwarded-For`, limits body size, and `SERVER_FORWARD_HEADERS_STRATEGY=native` is set only behind it.
- [ ] Notify URL reachable from PayHere; ideally allow only PayHere IP ranges.
- [ ] Swagger is off (prod profile); `/actuator/**` is not publicly routed except `/actuator/health`; metrics credentials set or blank.
- [ ] Database: profile `postgres`; a restricted application user (no DDL after migrations, or a separate migration user); TLS (`sslmode=require`); not reachable from the internet.
- [ ] Backups configured (encrypted, off-server) and a restore tested.
- [ ] Alerts configured (see OPERATIONS.md); logs shipped; AUDIT events retained.
- [ ] Frontend: tokens handled per the README notes; text rendered escaped; CSP configured on the storefront.

## Secret rotation

* **JWT secret**: change `APP_JWT_SECRET` and restart: every access token is invalid, refresh tokens still work, so users renew silently. Do it when someone with access leaves or a leak is suspected.
* **PayHere secret**: change it in the PayHere dashboard and the environment at the same time; payments in flight during the switch may fail verification.
* **Metrics credentials**: change both sides (app and Prometheus).
* **A user's sessions**: changing their password (or suspending their store) ends all their sessions immediately.

## Incident basics

1. Contain: suspend the store or disable the account; rotate the affected secret; revoke sessions (password change).
2. Investigate with the AUDIT log: filter by `event=` and the `traceId`/`orderId`/`userId` involved.
3. Signals worth alerting on: `PAYMENT_SIGNATURE_INVALID`, `PAYMENT_AMOUNT_MISMATCH`, `REFRESH_TOKEN_REUSE`, repeated `LOGIN_FAILURE` or `ACCOUNT_LOCKED`, `RATE_LIMITED` bursts.
4. Record what happened and the fix in `docs/DECISIONS.md` if it changes the design.

## Known gaps

Per-request user lookup is not cached (add a short cache for high traffic), multi-factor authentication, email verification, password-reset flow, GDPR-style export/delete, shared (Redis) rate limiting, WAF, automated secret rotation, token deny-list beyond per-user versioning, and refunds via API.
