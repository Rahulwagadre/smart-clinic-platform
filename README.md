# Smart Clinic Platform

A web app where each clinic registers as its own tenant and runs its appointments, visits and billing online.

**Status:** in development. Clinic registration, staff logins, doctor schedules and leave, patients, booking, check-in, visit notes, prescriptions, invoices, alerts and the admin dashboard work today. The public demo is ready to deploy and gets its link here once it is live.

## Run it on your computer

You need JDK 21, Node.js 22 and Docker.

```bash
# 1. Database (from the repo root)
docker compose up -d

# 2. API on http://localhost:8080
cd backend/smart-clinic-api
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# 3. Website on http://localhost:5173 (in a second terminal)
cd frontend/smart-clinic-ui
npm install
npm run dev
```

To try the sample clinics with one click, start the API with `DEMO_ENABLED=true`.

## Run the tests

```bash
cd backend/smart-clinic-api && ./mvnw verify      # needs the database from step 1
cd frontend/smart-clinic-ui && npm run lint && npm test

# The full demo run in a real browser. It starts the API and website by itself.
cd backend/smart-clinic-api && ./mvnw -DskipTests package
cd frontend/smart-clinic-ui && npx playwright install chromium && npm run test:e2e
```

## Settings

The defaults suit local development. Set these on any server:

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_PRIVATE_KEY` | Key that signs logins. Create one with `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048`. Never commit it. |
| `JWT_TTL` | How long an access token lasts (default `15m`). The website renews it by itself. |
| `REFRESH_TOKEN_TTL` | How long a login lasts (default `7d`) |
| `SECURE_COOKIE` | Send the login cookie only over HTTPS (default `true`). Set `false` only for local work in Safari. |
| `CORS_ALLOWED_ORIGINS` | Website addresses allowed to call the API |
| `DEMO_ENABLED` | Adds two sample clinics that anyone can enter without a password. They are reset at every start and every night (default `false`). |

## How the code is organised

The API is one application with five modules: `identity` (clinics, staff, login), `scheduling` (settings, doctors, slots, appointments), `patient` (patients, visits, prescriptions), `billing` (invoices, payments) and `notification` (alerts). Each module has its own database schema, and other modules may only use its events. `ModuleBoundaryTest` fails the build when code crosses that line, so each module can later become its own service.

One visit shows how they work together: check-in opens a visit in `patient`, a completed visit completes the appointment in `scheduling`, and that drafts the invoice in `billing`. `notification` listens along the way. Everything happens in one transaction, so a failure leaves nothing half done.

## How double booking is prevented

Booking changes the slot from open to booked in one database statement that only succeeds while the slot is open. A unique rule on the appointment's slot backs it up. `AppointmentTest` sends 50 bookings for one slot at the same moment and expects exactly one to succeed.

## How clinics are kept apart

The clinic ID comes only from the signed login token, never from a URL or request body. Hibernate adds it to every query on tenant tables, and the database refuses a slot or appointment that mixes two clinics. `TenantIsolationTest` tries to cross that line on every endpoint.

## Going live

[deploy/README.md](deploy/README.md) explains how the app runs for free on Oracle Cloud and Cloudflare Pages, with HTTPS, nightly backups and automatic releases from `main`.
