# API reference (v1)

Base path: `/api/v1`. Interactive docs: `/swagger-ui.html` (dev profile only).
Updated every phase. Auth column becomes meaningful in Phase 2.

## Endpoints

| Method | Path | Description | Auth | Success | Errors |
|---|---|---|---|---|---|
| GET | `/api/v1/products` | Search products (paged) | Public | 200 `PageResponse<ProductResponse>` | 400 |
| GET | `/api/v1/products/featured` | Featured products (`limit` 1-24, default 8) | Public | 200 `ProductResponse[]` | 400 |
| GET | `/api/v1/products/best-selling` | Best sellers (`limit` 1-24, default 8) | Public | 200 `ProductResponse[]` | 400 |
| GET | `/api/v1/products/{id}` | Get one product | Public | 200 `ProductResponse` | 400 (id <= 0 or not a number), 404 |
| GET | `/api/v1/categories` | Active categories with counts | Public | 200 `CategoryResponse[]` | |
| GET | `/api/v1/categories/{slug}` | One category | Public | 200 `CategoryResponse` | 404 |
| GET | `/api/v1/banners` | Live banners (`placement` HERO or PROMO) | Public | 200 `BannerResponse[]` | 400 |
| GET | `/api/v1/admin/products` | List products incl. inactive | ADMIN | 200 `PageResponse<AdminProductResponse>` | 401, 403 |
| GET | `/api/v1/admin/products/{id}` | Get a product (any state) | ADMIN | 200 | 404 |
| POST | `/api/v1/admin/products` | Create a product | ADMIN | 201 + `Location` | 400 |
| PUT | `/api/v1/admin/products/{id}` | Replace a product's editable fields | ADMIN | 200 | 400, 404 |
| DELETE | `/api/v1/admin/products/{id}` | Deactivate (soft delete) | ADMIN | 204 | 404 |
| GET/POST | `/api/v1/admin/categories` | List all / create | ADMIN | 200 / 201 | 400, 409 |
| PUT/DELETE | `/api/v1/admin/categories/{id}` | Replace / delete | ADMIN | 200 / 204 | 404, 409 (slug in use, or category has products) |
| GET/POST | `/api/v1/admin/banners` | List all / create | ADMIN | 200 / 201 | 400 |
| GET/PUT/DELETE | `/api/v1/admin/banners/{id}` | Get / replace / delete | ADMIN | 200 / 200 / 204 | 404 |
| POST | `/api/v1/auth/register` | Create a CUSTOMER account | Public (rate limited) | 201 `UserResponse` | 400, 409, 429 |
| POST | `/api/v1/auth/login` | Sign in | Public (rate limited) | 200 `TokenResponse` | 400, 401 `INVALID_CREDENTIALS`, 429 |
| POST | `/api/v1/auth/refresh` | Rotate refresh token | Public (rate limited) | 200 `TokenResponse` | 400, 401 `INVALID_REFRESH_TOKEN`, 429 |
| POST | `/api/v1/auth/logout` | Revoke the session | Public (rate limited) | 204 | 400, 429 |
| GET | `/api/v1/users/me` | Current user profile | Bearer token | 200 `UserResponse` | 401 |
| GET | `/api/v1/admin/users` | List users | ADMIN | 200 `UserResponse[]` | 401, 403 |
| GET | `/api/v1/cart` | My cart with prices, issues and totals | Bearer | 200 `CartResponse` | 401 |
| POST | `/api/v1/cart/items` | Add a product | Bearer | 200 `CartResponse` | 400, 404, 409 |
| PUT | `/api/v1/cart/items/{productId}` | Set quantity | Bearer | 200 | 400, 404, 409 |
| DELETE | `/api/v1/cart/items/{productId}` | Remove an item | Bearer | 200 | |
| DELETE | `/api/v1/cart` | Empty the cart | Bearer | 204 | |
| POST | `/api/v1/cart/merge` | Merge a guest cart | Bearer | 200 | 400 |
| POST | `/api/v1/orders` | Place an order (header `Idempotency-Key`) | Bearer | 201 `OrderResponse` (200 on replay) | 400, 409 |
| GET | `/api/v1/orders` | My orders (paged) | Bearer | 200 `PageResponse<OrderSummaryResponse>` | |
| GET | `/api/v1/orders/{id}` | One of my orders | Bearer | 200 `OrderResponse` | 404 |
| POST | `/api/v1/orders/{id}/cancel` | Cancel my order | Bearer | 200 | 404, 409 |
| GET | `/api/v1/admin/orders` | All orders (`status`, `page`, `size`) | ADMIN | 200 | 403 |
| GET | `/api/v1/admin/orders/{id}` | Any order | ADMIN | 200 | 404 |
| PUT | `/api/v1/admin/orders/{id}/status` | Change status `{status, note}` | ADMIN | 200 | 404, 409 |
| GET | `/actuator/health` | Health (also `/liveness`, `/readiness`) | Public | 200 | 503 |

### Product search parameters (`GET /api/v1/products`)

| Parameter | Type | Default | Notes |
|---|---|---|---|
| `q` | text (max 100) | | every word must appear in name, brand or description |
| `category` | slug | | unknown slug returns an empty page |
| `minPrice`, `maxPrice` | number >= 0 | | `minPrice` must not exceed `maxPrice` |
| `minRating` | 0-5 | | |
| `featured` | boolean | | |
| `inStock` | boolean | false | true = only products with stock |
| `sort` | `NEWEST`, `PRICE_ASC`, `PRICE_DESC`, `RATING`, `POPULAR`, `NAME_ASC` | `NEWEST` | case-insensitive |
| `page` | 0-10000 | 0 | zero-based |
| `size` | 1-50 | 12 | |

Responses carry `Cache-Control: public, max-age=60` (categories 300).

### ProductResponse

```json
{ "id": 1, "name": "iPhone 15 Smartphone", "description": "...", "brand": "Apple",
  "price": 69999, "originalPrice": 79999, "discountPercent": 13, "currency": "LKR",
  "imageUrl": "https://...", "categoryId": 1, "category": "Electronics", "categorySlug": "electronics",
  "rating": 4.5, "reviewCount": 1240, "inStock": true, "featured": true }
```

### PageResponse

```json
{ "items": [ ... ], "page": 0, "size": 12, "totalItems": 30, "totalPages": 3, "hasNext": true }
```

### Cart and order payloads

```json
// POST /cart/items            { "productId": 1, "quantity": 2 }
// PUT  /cart/items/1          { "quantity": 3 }
// POST /cart/merge            { "items": [ { "productId": 1, "quantity": 2 } ] }

// CartResponse
{ "items": [ { "productId": 1, "name": "...", "imageUrl": "...", "unitPrice": 1000.00, "quantity": 2,
               "lineTotal": 2000.00, "available": true, "availableStock": 25, "issue": null } ],
  "itemCount": 2, "subtotal": 2000.00, "shippingFee": 350.00, "total": 2350.00, "currency": "LKR", "hasIssues": false }

// POST /orders   (header Idempotency-Key: 8-64 chars A-Z a-z 0-9 _ -)
{ "shippingAddress": { "fullName": "Ada Perera", "phone": "+94 77 123 4567", "line1": "12 Galle Road",
                       "line2": null, "city": "Colombo", "district": "Colombo", "postalCode": "00300", "country": "LK" },
  "paymentMethod": "CASH_ON_DELIVERY", "note": "Leave at gate" }

// PUT /admin/orders/{id}/status   { "status": "PROCESSING", "note": "Packed" }
```

`OrderResponse` contains `id`, `orderNumber`, `customerId`, `status`, `paymentMethod`, `items[]` (frozen prices), `shippingAddress`,
`subtotal`, `shippingFee`, `total`, `currency`, `history[]` (`status`, `at`, `note`, `changedBy`), `createdAt`, `updatedAt`.
Order statuses: `PENDING_PAYMENT`, `CONFIRMED`, `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`.

### Admin write payloads

* **Product** (`POST`/`PUT`, send every field): `name`, `description`, `brand`, `price` (> 0, 2 decimals), `originalPrice` (null or >= price),
  `categoryId` (existing, active), `imageUrl` (https or relative), `stock` (>= 0), `featured` (default false), `active` (default true).
* **Category**: `name`, optional `slug` (derived from the name when omitted), `imageUrl`, `displayOrder`, `active`.
* **Banner**: `placement`, `badge`, `title`, `subtitle`, `buttonText`, `linkUrl` (relative path only), `imageUrl`,
  `backgroundColor` (`#RRGGBB`), `displayOrder`, `active`, `startsAt`, `endsAt` (ISO-8601, end after start).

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
* `Idempotency-Key` on `POST /api/v1/orders` (required); `Idempotent-Replay: true` on a replayed response.

* Request/response `X-Correlation-Id`: trace id (see README).
