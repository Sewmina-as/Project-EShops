# API reference (v1)

Base path: `/api/v1`. Interactive docs: `/swagger-ui.html` (dev profile only).
Updated every phase. Auth column becomes meaningful in Phase 2.

## Endpoints

| Method | Path | Description | Auth | Success | Errors |
|---|---|---|---|---|---|
| GET | `/api/v1/products` | List all products | Public | 200 `ProductResponse[]` | 500 |
| GET | `/api/v1/products/{id}` | Get one product | Public | 200 `ProductResponse` | 400 (id <= 0 or not a number), 404 |
| GET | `/actuator/health` | Health (also `/liveness`, `/readiness`) | Public | 200 | 503 |

### ProductResponse

```json
{ "id": 1, "name": "iPhone 15 Smartphone", "price": 69999, "imageUrl": "https://...", "category": "Electronics", "rating": 4.5 }
```

## Error codes

| `code` | HTTP | Meaning |
|---|---|---|
| `BAD_REQUEST` | 400 | Malformed request (bad JSON, wrong type, missing parameter) |
| `VALIDATION_FAILED` | 400 | Field validation failed; see `errors[]` |
| `UNAUTHORIZED` | 401 | Authentication required or invalid (Phase 2) |
| `FORBIDDEN` | 403 | Authenticated but not allowed (Phase 2) |
| `RESOURCE_NOT_FOUND` | 404 | Entity or route does not exist |
| `METHOD_NOT_ALLOWED` | 405 | HTTP method not supported on this path |
| `CONFLICT` | 409 | State conflict (duplicate, stock, stale version) |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Wrong Content-Type |
| `TOO_MANY_REQUESTS` | 429 | Rate limit hit (Phase 2) |
| `INTERNAL_ERROR` | 500 | Unexpected server error; quote `traceId` |
| `UPSTREAM_ERROR` | 502 | Dependent service returned an error |
| `SERVICE_UNAVAILABLE` | 503 | Dependent service unreachable / app overloaded |
| `UPSTREAM_TIMEOUT` | 504 | Dependent service timed out |

## Headers

* Request/response `X-Correlation-Id`: trace id (see README).
