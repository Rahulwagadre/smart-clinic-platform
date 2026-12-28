# Smart Clinic Platform

A web app where each clinic registers as its own tenant and runs its appointments, visits and billing online.

**Status:** in development. Clinic registration, staff logins, doctor schedules and leave, patients, booking, check-in, visit notes, prescriptions, invoices, alerts and the admin dashboard work today. The public demo is ready to deploy and gets its link here once it is live.

## Run it on your computer

You need JDK 21, Node.js 22 or 24, and Docker.

```bash
docker compose up -d      # database and Kafka
./run-local.sh            # Linux or Mac
run-local.cmd             # Windows (in PowerShell: .\run-local.cmd)
```

Then open http://localhost:5173. The script builds everything, starts all parts and turns on the sample clinics.

| Part | Folder | Port |
| --- | --- | --- |
| Website | `frontend/smart-clinic-ui` | 5173 |
| Gateway | `backend/gateway` | 8080 |
| Identity service | `backend/identity-service` | 8085 |
| Scheduling service | `backend/scheduling-service` | 8081 |
| Notification service | `backend/notification-service` | 8082 |
| Billing service | `backend/billing-service` | 8083 |
| Patient service | `backend/patient-service` | 8084 |

To work on one service, start it from your IDE and leave the others running.

## Run the tests

```bash
cd backend && ./mvnw verify                        # needs the database, brings its own Kafka
cd frontend/smart-clinic-ui && npm run lint && npm test

# The full demo run in a real browser. It starts all services by itself.
cd backend && ./mvnw -DskipTests package
cd frontend/smart-clinic-ui && npx playwright install chromium && npm run test:e2e
```

## Settings

The defaults suit local development. Set these on any server:

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection, one database per service |
| `KAFKA_SERVERS` | Kafka address |
| `JWKS_URL` | Where all services except identity get the public key that checks logins |
| `IDENTITY_URL`, `SCHEDULING_URL`, `BILLING_URL`, `PATIENT_URL`, `NOTIFICATION_URL` | Where the gateway finds the services. Scheduling also needs `PATIENT_URL`. |
| `JWT_PRIVATE_KEY` | Key that signs logins. Create one with `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048`. Never commit it. |
| `JWT_TTL` | How long an access token lasts (default `15m`). The website renews it by itself. |
| `REFRESH_TOKEN_TTL` | How long a login lasts (default `7d`) |
| `SECURE_COOKIE` | Send the login cookie only over HTTPS (default `true`). Set `false` only for local work in Safari. |
| `CORS_ALLOWED_ORIGINS` | Website addresses that may call the gateway |
| `DEMO_ENABLED` | Adds two sample clinics that anyone can enter without a password. They are reset at every start and every night (default `false`). |

## How the code is organised

The app started as one application (tag `v1.0-monolith`) and was split into five services behind a gateway.

- **Gateway:** the one address that browsers call. It turns away false tokens and sends each request to the right service.
- **Identity service:** clinics, staff and logins. Only this service has the private key that creates logins. The others check them with the public key, and keep that key for a while, so people who are signed in can go on working when identity is down.
- **Scheduling service:** working hours, leave, slots and appointments.
- **Patient service:** patients, visits and prescriptions. A visit opens when a patient is checked in.
- **Billing service:** drafts an invoice when a visit is completed, and records payments.
- **Notification service:** turns events into alerts.
- Each service has its own database and login, and keeps a small copy of what it needs from others.
- **common:** a small library with the login check, the clinic filter, the error format, and sending and receiving events.

## How events travel without getting lost

1. A service saves an event in the table `outbox_events`, in the same transaction as the change itself. A booking that fails leaves no event.
2. `OutboxPublisher` sends waiting events to Kafka and then deletes them. While Kafka is down they wait, and booking still works.
3. The receiver saves its work and the event ID together. An event that arrives twice gives one invoice and one alert.
4. An event that cannot be handled is tried three more times and then moved to a topic that ends in `-dlt`, so it does not hold up the others.

The example messages in `backend/event-contracts` are checked by both sides, so a change that would break the other service fails a build. CI also stops the notification service, Kafka, billing, the patient service and identity in turn, keeps booking and treating patients, and expects every alert and invoice afterwards.

## When a service asks another directly

There is one direct call. A receptionist often books seconds after adding a patient, before the event has arrived. Scheduling then asks the patient service through OpenFeign, with the user's own login, so the same clinic and role rules apply. Resilience4j limits the call to 2 seconds and one more try, and stops calling for 15 seconds after repeated failures. Known patients can be booked even when the patient service is down.

## How double booking is prevented

Booking changes the slot from open to booked in one database statement that only succeeds while the slot is open. A unique rule on the appointment's slot backs it up. `AppointmentTest` sends 50 bookings for one slot at the same moment and expects exactly one to succeed.

## How clinics are kept apart

The clinic ID comes only from the signed login token, never from a URL or request body. Hibernate adds it to every query on tenant tables, and the database refuses a slot or appointment that mixes two clinics. `TenantIsolationTest` tries to cross that line on every endpoint.

## Going live

[deploy/README.md](deploy/README.md) explains how the app runs for free on Oracle Cloud and Cloudflare Pages, with HTTPS, nightly backups and automatic releases from `main`.
