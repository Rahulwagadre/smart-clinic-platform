# Smart Clinic Platform

[![CI](https://github.com/Rahulwagadre/smart-clinic-platform/actions/workflows/ci.yml/badge.svg?branch=dev)](https://github.com/Rahulwagadre/smart-clinic-platform/actions/workflows/ci.yml)

A web app where each clinic registers as its own tenant and runs its appointments, visits and billing online. Five Spring Boot services behind a gateway, connected by Kafka, with a React website.

![A doctor's view of a visit, with the patient's allergies and past visits](docs/images/visit.png)

**What it does**

- **Receptionist:** adds patients, books, moves and cancels appointments, checks patients in, takes payments
- **Doctor:** sees who is waiting, writes the note and prescription, looks up past visits
- **Admin:** adds staff, sets working hours, leave and fees, sees the day's numbers

**What is worth a look**

- 50 people book the same slot at once and exactly one gets it. [How](docs/architecture.md#no-double-booking)
- Alerts and invoices survive outages. CI stops Kafka and four of the services in turn to prove it. [How](docs/architecture.md#events-are-never-lost)
- Tests in every service try to reach another clinic's data, and fail the build if one succeeds. [How](docs/architecture.md#clinics-are-kept-apart)
- A load test found a page that was 12 times slower than it had to be. [What happened](docs/architecture.md#load-test)
- Prometheus and Grafana watch every service, and CI proves that a stopped one is reported. [How](docs/architecture.md#monitoring)

**Built with** Java 21, Spring Boot 4, Spring Cloud Gateway, OpenFeign, Resilience4j, Kafka, PostgreSQL, Hibernate, Flyway, React 19, TypeScript, Redux Toolkit, Tailwind CSS, Docker, Prometheus, Grafana, GitHub Actions, Playwright.

[The architecture page](docs/architecture.md) explains the design, the decisions and their price. [The technical guide](docs/technical-guide.md) goes through every part in detail, and [the design patterns page](docs/design-patterns.md) lists each pattern with its problem and its code. The same app before the split is at the tag [`v1.0-monolith`](https://github.com/Rahulwagadre/smart-clinic-platform/tree/v1.0-monolith).

**Status:** complete and ready to deploy. The link to the public demo follows here.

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

[All commands](docs/commands.md) lists what else you can run: logs, Kafka, the database, monitoring, backups and tests.

### With monitoring

This runs the backend in Docker as on the real server, with the dashboard. It needs about 5 GB of free memory. On Windows, run it inside WSL, after closing the windows of `run-local.cmd`.

```bash
./run-with-monitoring.sh        # shows the address and password of the dashboard
./run-with-monitoring.sh stop
```

Start the website with `npm run dev` in `frontend/smart-clinic-ui`. These containers have their own data, separate from `run-local`.

## Run the tests

```bash
cd backend && ./mvnw verify                        # needs the database, brings its own Kafka
cd frontend/smart-clinic-ui && npm run lint && npm test

# The full demo run in a real browser. It starts all services by itself.
cd backend && ./mvnw -DskipTests package
cd frontend/smart-clinic-ui && npx playwright install chromium && npm run test:e2e
```

## Load test

With the app running: `node load-test/booking.mjs 50 30` lets 50 people work at once for 30 seconds each. It registers its own clinic and leaves other data alone. [Results](docs/architecture.md#load-test)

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

## Going live

[deploy/README.md](deploy/README.md) explains how the app runs for free on Oracle Cloud and Cloudflare Pages, with HTTPS, nightly backups and automatic releases from `main`.
