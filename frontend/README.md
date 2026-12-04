# Kadevia storefront

Run npm ci and npm run dev from this directory after starting the PostgreSQL-backed API. The storefront uses BACKEND_API_URL for the internal API address and PUBLIC_ORIGIN for the browser origin. The defaults are http://localhost:8080 and the request origin. Set PUBLIC_ORIGIN explicitly behind a reverse proxy.

Run npm run lint and npm run build before release. The frontend Dockerfile enables Next.js standalone output for the runtime container. The root README covers local setup, seeded users, checkout, external sandbox configuration and production deployment.

[Full setup guide](../README.md)
