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
| POST | `/api/v1/payments/orders/{orderId}/checkout` | Signed PayHere form fields | Bearer | 200 `PaymentCheckoutResponse` | 404, 409 |
| GET | `/api/v1/payments/orders/{orderId}` | Payment attempts of my order | Bearer | 200 `PaymentResponse[]` | 404 |
| POST | `/api/v1/payments/payhere/notify` | PayHere server notification (form-encoded) | Signature | 200 | 400, 404 |
| POST | `/api/v1/dev/payments/orders/{orderId}/simulate` | Dev only: simulate PayHere (`result`) | Bearer (dev) | 204 | 404 |
| GET | `/api/v1/admin/payments` | All payments (`status`, `page`, `size`) | ADMIN | 200 | 403 |
| GET | `/api/v1/products/{id}/reviews` | Reviews (`sort`, `page`, `size`) | Public | 200 `PageResponse<ReviewResponse>` | 404 |
| POST | `/api/v1/products/{id}/reviews` | Review a delivered product | Bearer | 201 | 400, 403, 404, 409 |
| GET | `/api/v1/reviews/mine` | My reviews | Bearer | 200 | |
| PUT | `/api/v1/reviews/{id}` | Replace my review | Bearer | 200 | 403, 404 |
| DELETE | `/api/v1/reviews/{id}` | Delete (author or ADMIN) | Bearer | 204 | 403, 404 |
| GET | `/api/v1/wishlist` | My wishlist | Bearer | 200 `WishlistItemResponse[]` | |
| PUT / DELETE | `/api/v1/wishlist/{productId}` | Save / remove (idempotent) | Bearer | 204 | 404, 409 (full) |
| POST | `/api/v1/newsletter/subscribers` | Sign up `{email}` | Public (rate limited) | 202 `{message}` | 400, 429 |
| POST | `/api/v1/newsletter/confirm` | Confirm `{token}` | Public (rate limited) | 204 | 400 |
| POST | `/api/v1/newsletter/unsubscribe` | Unsubscribe `{token}` | Public (rate limited) | 204 | 400 |
| GET | `/api/v1/admin/newsletter/subscribers` | Subscribers (`status`) | ADMIN | 200 | 403 |
| POST | `/api/v1/users/me/password` | Change password `{currentPassword, newPassword}` | Bearer | 204 | 400, 429 |
| GET | `/api/v1/stores/{slug}` | Public store info (active stores) | Public | 200 `StorePublicResponse` | 400, 404 |
| POST | `/api/v1/vendor/store` | Apply for a store | Bearer | 201 `StoreResponse` | 400, 409 |
| GET / PUT | `/api/v1/vendor/store` | My store / update it | Bearer | 200 | 404 |
| GET | `/api/v1/vendor/products` | My products (`q`, `category`, `active`, `sort`, `page`, `size`) | VENDOR | 200 `PageResponse<AdminProductResponse>` | 403 |
| GET / PUT / DELETE | `/api/v1/vendor/products/{id}` | My product | VENDOR | 200 / 200 / 204 | 404 |
| POST | `/api/v1/vendor/products` | Create a product in my store | VENDOR | 201 | 400 |
| GET | `/api/v1/vendor/orders` | My shipments (`status`, `page`, `size`) | VENDOR | 200 `PageResponse<VendorOrderSummaryResponse>` | 403 |
| GET | `/api/v1/vendor/orders/{orderId}` | My part of an order | VENDOR | 200 `VendorOrderResponse` | 404 |
| PUT | `/api/v1/vendor/orders/{orderId}/shipments/{shipmentId}/status` | Move my shipment | VENDOR | 200 `VendorOrderResponse` | 400, 404, 409 |
| GET | `/api/v1/admin/stores` | Stores (`status`) | ADMIN | 200 | 403 |
| PUT | `/api/v1/admin/stores/{id}/status` | Approve / reject / suspend / reinstate | ADMIN | 200 | 404, 409 |
| PUT | `/api/v1/admin/orders/{id}/shipments/{shipmentId}/status` | Move any shipment | ADMIN | 200 `OrderResponse` | 400, 404, 409 |
| GET | `/actuator/prometheus` | Metrics (HTTP Basic scraper credentials) | Basic | 200 | 401 |
| GET | `/actuator/info` | Version and build info | ADMIN | 200 | 401, 403 |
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

### Payments, reviews, newsletter payloads

```json
// POST /payments/orders/{id}/checkout  ->  PaymentCheckoutResponse
{ "checkoutUrl": "https://sandbox.payhere.lk/pay/checkout", "method": "POST",
  "fields": { "merchant_id": "...", "return_url": "...", "cancel_url": "...", "notify_url": "...",
              "order_id": "SK-20261108-ABC234", "items": "...", "currency": "LKR", "amount": "2350.00",
              "first_name": "...", "last_name": "...", "email": "...", "phone": "...", "address": "...",
              "city": "...", "country": "Sri Lanka", "hash": "..." } }

// PaymentResponse
{ "id": "uuid", "orderId": "uuid", "status": "SUCCESS", "amount": 2350.00, "currency": "LKR",
  "gatewayPaymentId": "320025156250", "note": null, "createdAt": "...", "updatedAt": "..." }

// POST /products/{id}/reviews   { "rating": 5, "title": "Great", "comment": "Works well." }
// ReviewResponse                { "id": "uuid", "productId": 1, "authorName": "Ada L.", "rating": 5, "title": "...", "comment": "...", ... }

// POST /newsletter/subscribers  { "email": "a@b.com" }  ->  202 { "message": "If the address is valid, a confirmation email is on its way." }
// POST /newsletter/confirm      { "token": "..." }
// POST /users/me/password       { "currentPassword": "...", "newPassword": "..." }
```

Payment statuses: `INITIATED`, `PENDING`, `SUCCESS`, `FAILED`, `CANCELLED`, `CHARGEDBACK`. Subscriber statuses: `PENDING`, `CONFIRMED`, `UNSUBSCRIBED`.

### Vendor and shipment payloads

```json
// POST/PUT /vendor/store          { "name": "Acme Gadgets", "description": "..." }
// PUT /admin/stores/{id}/status   { "status": "ACTIVE" }       // ACTIVE | REJECTED | SUSPENDED
// PUT .../shipments/{id}/status   { "status": "SHIPPED", "trackingNumber": "TRK 123", "note": "Handed to courier" }

// OrderResponse.shipments[]
{ "id": "uuid", "soldBy": "Acme Gadgets", "status": "SHIPPED", "trackingNumber": "TRK 123", "subtotal": 2000.00,
  "items": [ ... ], "history": [ ... ] }

// VendorOrderResponse (no customer account, other sellers, totals or payment data)
{ "orderId": "uuid", "orderNumber": "SK-...", "shipmentId": "uuid", "status": "CONFIRMED", "trackingNumber": null,
  "subtotal": 2000.00, "currency": "LKR", "items": [ ... ], "shippingAddress": { ... }, "note": null, "history": [ ... ] }
```

Store statuses: `PENDING`, `ACTIVE`, `SUSPENDED`, `REJECTED`. Shipments use the order statuses; allowed shipment targets are `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`.
Order status derivation: all delivered = `DELIVERED`; all shipped or delivered = `SHIPPED`; any being prepared or further = `PROCESSING`; otherwise `CONFIRMED` (or `PENDING_PAYMENT` while unpaid); cancelled shipments are ignored unless all are cancelled.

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
| `PAYLOAD_TOO_LARGE` | 413 | Request body over the limit (default 1 MB) |

## Headers

* `Authorization: Bearer <accessToken>` on protected requests.
* `Retry-After` on 429 responses.
* `Idempotency-Key` on `POST /api/v1/orders` (required); `Idempotent-Replay: true` on a replayed response.

* Request/response `X-Correlation-Id`: trace id (see README).
