# Smart Clinic Platform

A web app where each clinic registers as its own tenant and runs its appointments, visits and billing online.

**Status:** in development. Clinic registration, login, clinic settings, doctors, weekly hours and slot creation work today. Patients, booking, visits and billing come next.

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

## Run the tests

```bash
cd backend/smart-clinic-api && ./mvnw verify      # needs the database from step 1
cd frontend/smart-clinic-ui && npm run lint && npm test
```

## Settings

The defaults suit local development. Set these on any server:

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_PRIVATE_KEY` | Key that signs logins. Create one with `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048`. Never commit it. |
| `JWT_TTL` | How long a login lasts (default `8h`) |
| `CORS_ALLOWED_ORIGINS` | Website addresses allowed to call the API |

## How clinics are kept apart

The clinic ID comes only from the signed login token, never from a URL or request body. Hibernate adds it to every query on tenant tables, and the database refuses a schedule or slot whose doctor belongs to another clinic. `TenantIsolationTest` tries to cross that line on every endpoint.
