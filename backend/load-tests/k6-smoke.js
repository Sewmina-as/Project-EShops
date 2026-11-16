// Load smoke test for ShopKart (https://k6.io).
//   k6 run -e BASE_URL=http://localhost:8080 load-tests/k6-smoke.js
//
// Runs against the DEV profile (it logs in as the seeded demo customer). Browsing is public; the cart part
// exercises authenticated, per-user state. Checkout is deliberately NOT included so the test does not deplete stock.
// Raise the rate limit first or the login step will (correctly) start returning 429:
//   APP_SECURITY_RATE_LIMIT_AUTH_REQUESTS=100000
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  stages: [
    { duration: '30s', target: 20 },   // ramp up
    { duration: '1m', target: 20 },    // steady
    { duration: '10s', target: 0 },    // ramp down
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],           // under 1% errors
    http_req_duration: ['p(95)<500'],          // 95% of requests under 500 ms
  },
};

export function setup() {
  const res = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: 'customer@shopkart.local', password: 'ChangeMe!12345' }),
    { headers: { 'Content-Type': 'application/json' } });
  check(res, { 'login ok': (r) => r.status === 200 });
  return { token: res.json('accessToken') };
}

export default function (data) {
  const auth = { headers: { Authorization: `Bearer ${data.token}`, 'Content-Type': 'application/json' } };

  check(http.get(`${BASE}/api/v1/products?size=12`), { 'products 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/v1/products/featured`), { 'featured 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/v1/categories`), { 'categories 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/v1/products/1`), { 'detail 200': (r) => r.status === 200 });

  check(http.post(`${BASE}/api/v1/cart/items`, JSON.stringify({ productId: 1, quantity: 1 }), auth),
    { 'add to cart 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/v1/cart`, auth), { 'cart 200': (r) => r.status === 200 });
  check(http.del(`${BASE}/api/v1/cart`, null, auth), { 'clear cart 204': (r) => r.status === 204 });

  sleep(1);
}
