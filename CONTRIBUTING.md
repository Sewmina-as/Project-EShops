# Contributing to Kadevia

Start with the [README](README.md) and try the two-store purchase. It demonstrates how checkout and seller fulfillment fit together.

## Reporting an issue

Include the affected page, your role, steps to reproduce, and the expected and actual behavior. For startup errors, include the first relevant log entry. Remove passwords, cookies, payment credentials and customer details before sharing logs or screenshots.

## Making a change

Fork the repository and create a branch. Keep your pull request focused on one change, explain the user-visible behavior and describe how you tested it. Include a desktop or mobile screenshot for visual changes.

## Running the checks

In backend, use Java 21 and run .\mvnw.cmd verify on Windows. In frontend, run npm ci, npm run lint and npm run build.

To check checkout retries, split shipments, seller isolation and simulated payments, start a disposable seeded local demo and run:

```sh
node scripts/smoke-marketplace.mjs
```

The scenario creates a customer and orders and consumes sample inventory. Use a dedicated test database.
