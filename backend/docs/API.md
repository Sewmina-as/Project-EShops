# API reference (v1)

Base path: `/api/v1`. Interactive docs: `/swagger-ui.html` (dev profile only).
Updated every phase. Auth column becomes meaningful in Phase 2.

## Endpoints

| Method | Path | Description | Auth | Success | Errors |
|---|---|---|---|---|---|
| GET | `/api/v1/products` | List all products | Public | 200 `ProductResponse[]` | 500 |
| GET | `/api/v1/products/{id}` | Get one product | Public | 200 `ProductResponse` | 400 (id <= 0 or not a number), 404 |
| POST | `/api/v1/auth/register` | Create a CUSTOMER account | Public (rate limited) | 201 `UserResponse` | 400, 409, 429 |
| POST | `/api/v1/auth/login` | Sign in | Public (rate limited) | 200 `TokenResponse` | 400, 401 `INVALID_CREDENTIALS`, 429 |
| POST | `/api/v1/auth/refresh` | Rotate refresh token | Public (rate limited) | 200 `TokenResponse` | 400, 401 `INVALID_REFRESH_TOKEN`, 429 |
| POST | `/api/v1/auth/logout` | Revoke the session | Public (rate limited) | 204 | 400, 429 |
| GET | `/api/v1/users/me` | Current user profile | Bearer token | 200 `UserResponse` | 401 |
| GET | `/api/v1/admin/users` | List users | ADMIN | 200 `UserResponse[]` | 401, 403 |
| GET | `/actuator/health` | Health (also `/liveness`, `/readiness`) | Public | 200 | 503 |

### ProductResponse

```json
{ "id": 1, "name": "iPhone 15 Smartphone", "price": 69999, "imageUrl": "https://...", "category": "Electronics", "rating": 4.5 }
```

### Request / response bodies

```json
// POST /auth/register
{ "email": "a@b.com", "password": "at-least-10-chars-1", "fullName": "Ada Lovelace" }
// -> 201 UserResponse
{ "id": "uuid", "email": "a@b.com", "fullName": "Ada Lovelace", "roles": ["CUSTOMER"], "createdAt": "2026-11-08T09:00:00Z" }

// POST /auth/login  { "email": "...", "password": "..." }
// POST /auth/refresh and /auth/logout  { "refreshToken": "..." }
// -> TokenResponse
{ "accessToken": "eyJ...", "tokenType": "Bearer", "expiresIn": 900, "refreshToken": "opaque-single-use-token" }
```

Password rules: 10-72 characters, at least one letter and one digit. Public endpoints other than `/auth/**` and
product reads do not exist: everything else needs `Authorization: Bearer <accessToken>`.

## Error codes

| `code` | HTTP | Meaning |
|---|---|---|
| `BAD_REQUEST` | 400 | Malformed request (bad JSON, wrong type, missing parameter) |
| `VALIDATION_FAILED` | 400 | Field validation failed; see `errors[]` |
| `UNAUTHORIZED` | 401 | Missing, invalid or expired access token (`WWW-Authenticate: Bearer`) |
| `INVALID_CREDENTIALS` | 401 | Wrong email/password, disabled or locked account (deliberately indistinguishable) |
| `INVALID_REFRESH_TOKEN` | 401 | Refresh token unknown, expired, revoked or reused |
| `FORBIDDEN` | 403 | Authenticated but lacks the required role |
| `RESOURCE_NOT_FOUND` | 404 | Entity or route does not exist |
| `METHOD_NOT_ALLOWED` | 405 | HTTP method not supported on this path |
| `CONFLICT` | 409 | State conflict (duplicate, stock, stale version) |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Wrong Content-Type |
| `TOO_MANY_REQUESTS` | 429 | Rate limit hit; see `Retry-After` header (seconds) |
| `INTERNAL_ERROR` | 500 | Unexpected server error; quote `traceId` |
| `UPSTREAM_ERROR` | 502 | Dependent service returned an error |
| `SERVICE_UNAVAILABLE` | 503 | Dependent service unreachable / app overloaded |
| `UPSTREAM_TIMEOUT` | 504 | Dependent service timed out |

## Headers

* `Authorization: Bearer <accessToken>` on protected requests.
* `Retry-After` on 429 responses.

* Request/response `X-Correlation-Id`: trace id (see README).
