# Technical guide

How the Smart Clinic Platform is built, part by part. For the design in short, read [architecture.md](architecture.md) first. The patterns behind it are listed in [design-patterns.md](design-patterns.md).

- [Tech stack](#tech-stack)
- [High-level design](#high-level-design)
- [How the parts talk to each other](#how-the-parts-talk-to-each-other)
- [Low-level design](#low-level-design)
- [Frontend](#frontend)
- [Docker](#docker)
- [GitHub Actions](#github-actions)
- [Monitoring](#monitoring)
- [Testing](#testing)
- [Trade-offs and limits](#trade-offs-and-limits)

## Tech stack

| Tool | What it does here | Why this one |
| --- | --- | --- |
| Java 21, Spring Boot 4.1 | All services | Current long-term Java version, and the standard for Java backends |
| Spring Cloud Gateway (web MVC) | The one address browsers call | Same programming model as the services. Virtual threads make waiting cheap |
| Spring Security, JWT (RS256) | Login check in the gateway and in every service | Services check a token alone, without asking identity each time |
| Spring Data JPA, Hibernate | Database access | `@TenantId` adds the clinic filter to every query |
| Flyway | Database changes as numbered SQL files | The same changes run on every machine, in order. Hibernate only validates |
| PostgreSQL 16 | One database per service | Strong transactions and rules, which booking and billing need |
| Apache Kafka 4 (KRaft) | Events between services | Keeps events while a service is down, and keeps order per key. KRaft needs no ZooKeeper |
| OpenFeign | The one direct call between services | An HTTP call written as a Java interface |
| Resilience4j | Retry and circuit breaker for that call | A slow service cannot slow down the caller |
| React 19, TypeScript, Vite | Website | Types catch mistakes before the browser does. Vite builds fast |
| Redux Toolkit, RTK Query | Login state and all server data | Caching, reloading and loading states without own code |
| Tailwind CSS 4 | Styling | No separate style files to keep in step |
| Docker, Docker Compose | Packaging and running all parts | One command starts the same setup everywhere |
| Caddy | HTTPS in front of the gateway | Gets and renews the certificate by itself |
| GitHub Actions, GHCR | Tests, images, releases | Lives next to the code |
| Prometheus, Alertmanager, Grafana | Numbers, alerts, dashboard | The usual open-source set, and Spring supports it directly |
| JUnit, Vitest, Playwright | Backend, website and full browser tests | Each covers a different level |

## High-level design

Each service owns one business area and its data. The browser only talks to the gateway, and services mostly tell each other what happened through Kafka.

```mermaid
flowchart TB
    browser[Browser with the React website] --> gateway[Caddy and the API gateway]
    gateway --> identity[Identity<br/>clinics, staff, logins]
    gateway --> scheduling[Scheduling<br/>hours, slots, bookings]
    gateway --> patient[Patient<br/>patients, visits, prescriptions]
    gateway --> billing[Billing<br/>invoices, payments]
    gateway --> notification[Notification<br/>alerts]
    scheduling -. "direct call (Feign)" .-> patient
    identity --> kafka{{Kafka}}
    scheduling <--> kafka
    patient <--> kafka
    billing <--> kafka
    kafka --> notification
```

| Service | Port | Owns | Listens to |
| --- | --- | --- | --- |
| Gateway | 8080 | Nothing, it only forwards | – |
| Scheduling | 8081 | Doctors' profiles, hours, leave, slots, appointments, clinic settings | `patient.events`, `identity.events` |
| Notification | 8082 | Alerts | `appointment.events`, `billing.events`, `demo.events` |
| Billing | 8083 | Invoices, payments, invoice numbers | `patient.events`, `appointment.events`, `demo.events` |
| Patient | 8084 | Patients, visits, prescriptions | `appointment.events`, `demo.events`, `patient.import` |
| Identity | 8085 | Clinics, staff, logins, refresh tokens | – |

`demo.events` resets the sample clinics every night. `patient.import` moved old patients and visits when that service was split off.

**Why these borders.** Each follows who does the work and what must be saved together. A booking and its slot must change in one transaction, so both are in scheduling. An invoice can follow a second later, so billing is separate.

**Why a monolith first.** The first complete version is tagged `v1.0-monolith`. The borders were clear and tested before a network came between them. Then notification, billing, patient and identity moved out one at a time.

**Shared code.** The small library `common` holds what every service needs: the login check, the clinic filter, the error format, the outbox and the metrics. It holds no business rules.

## How the parts talk to each other

| Way | Used for | Why |
| --- | --- | --- |
| Browser → gateway → service (HTTP) | Everything a person clicks | The person waits for an answer |
| Service → Kafka → service (event) | Telling others what happened | The sender must not wait or fail because another service is down |
| Scheduling → patient (Feign, HTTP) | Booking a patient who was added seconds ago | The receptionist waits, and the event may not have arrived yet |

### The gateway

It picks the service by path, for example `/api/v1/invoices/**` goes to billing. Paths that are not listed are not reachable. It also stops false or expired tokens early and gives every request an ID. That ID goes into the logs of every service and travels with the events, so one search shows the whole story of a click.

If a service is down, the gateway answers 503 with a clear message. The other pages keep working.

### Events through Kafka

```mermaid
sequenceDiagram
    actor R as Receptionist
    actor D as Doctor
    participant S as Scheduling
    participant P as Patient
    participant B as Billing
    participant N as Notification
    R->>S: Checks the patient in
    S-)P: AppointmentCheckedIn (opens a visit)
    S-)N: AppointmentCheckedIn (tells the doctor)
    D->>P: Writes the note, completes the visit
    P-)S: VisitCompleted
    S-)B: AppointmentCompleted
    B-)N: InvoiceDrafted (tells reception)
    R->>B: Records the payment
    B-)N: InvoicePaid (tells the admin)
```

Billing can be stopped without stopping the doctor. Its events wait in Kafka, and the invoice appears when billing is back.

| Topic | Sent by | Events |
| --- | --- | --- |
| `identity.events` | Identity | StaffCreated, StaffUpdated |
| `patient.events` | Patient | PatientSaved, VisitCompleted |
| `appointment.events` | Scheduling | AppointmentBooked, AppointmentMoved, AppointmentCancelled, AppointmentCheckedIn, AppointmentCompleted |
| `billing.events` | Billing | InvoiceDrafted, InvoicePaid |

- **Consumer groups:** each service reads with its own group, so every service gets every event.
- **Order:** events about the same appointment, patient, invoice or staff member share a key. Kafka keeps events with one key in order.
- **Contract:** [`backend/event-contracts`](../backend/event-contracts) holds one example JSON per event. The tests of sender and receiver both use it, so a breaking change fails the build.

### Local copies instead of joins

A service cannot read another's tables. Scheduling and billing therefore keep a small copy of each patient, with only name and phone, in `patient_refs`. The `PatientSaved` event updates it. The day's appointment list then needs no call to another service. The price is that a corrected name arrives a moment later.

### The one direct call

1. Before booking, scheduling looks for the patient in its own copy.
2. If the patient is missing, it asks the patient service through OpenFeign. The call carries the user's own token, so the same clinic and role rules apply.
3. Resilience4j protects the call: 1 second to connect, 2 seconds to answer, one more try, then a clear error.
4. If half of the last calls failed (at least 5 of up to 10), the circuit breaker opens. For 15 seconds no calls are made.
5. The call happens before the database transaction starts, so a slow answer never holds a database connection.

Patients who are already known can be booked even when the patient service is down.

## Low-level design

### Inside one service

Every service has the same layers.

| Package | Job | Example in scheduling |
| --- | --- | --- |
| `controller` | HTTP in and out, role check with `@PreAuthorize` | `AppointmentController` |
| `service` | Business rules and transactions | `AppointmentService`, `SlotService` |
| `entity` | Tables as classes, and rules about their own state | `Appointment.checkIn()` |
| `repository` | Database queries | `AppointmentSlotRepository` |
| `dto` | What the API accepts and returns, never the entity itself | `BookingRequest` |
| `event`, `messaging` | Events sent and received | `AppointmentBooked`, `SchedulingListener` |
| `client` | Direct calls to others | `PatientDirectory` |

### Main tables

| Database | Tables |
| --- | --- |
| identity | `clinics`, `users`, `refresh_tokens`, `outbox_events` |
| scheduling | `doctors`, `doctor_availability`, `doctor_leaves`, `clinic_settings`, `appointment_slots`, `appointments`, `patient_refs`, `outbox_events`, `processed_events` |
| patient | `patients`, `visits`, `prescription_items`, `outbox_events`, `processed_events` |
| billing | `invoices`, `invoice_items`, `payments`, `invoice_counters`, `patient_refs`, `outbox_events`, `processed_events` |
| notification | `notifications`, `processed_events` |

### Booking without double booking

One SQL statement changes the slot only while it is still open:

```sql
UPDATE appointment_slots SET status = 'BOOKED'
WHERE id = ? AND clinic_id = ? AND status = 'OPEN'
```

When two people book at the same moment, the database locks the row for the first. The second waits, then finds the status is no longer `OPEN`, and changes 0 rows. The code sees 0 and answers 409 "This slot was just taken". A unique rule on `appointments.slot_id` backs this up.

The full booking, in order:

1. Make sure the patient is known, with the direct call if needed.
2. Start a transaction and take the slot with the statement above.
3. Save the appointment, with the doctor's fee at this moment. Later price changes do not affect it.
4. Save `AppointmentBooked` in the outbox, in the same transaction.
5. Commit. If anything fails, all of it is undone.

**Slots are created on first look**, up to 14 days ahead, from working hours, breaks, leave, slot length and buffer. Reading needs no lock. Only when slots are missing is the doctor's row locked, so two requests cannot create the same slots.

**Appointment states:** `BOOKED` → `CHECKED_IN` → `COMPLETED`, or from `BOOKED` to `CANCELLED` or `NO_SHOW`. The entity itself refuses any other step. A `@Version` column stops two people from overwriting each other's change.

### Events that are never lost

Saving to the database and sending to Kafka are two systems. A crash in between would save a booking and lose its event.

```mermaid
flowchart LR
    subgraph sender["Sender: one transaction"]
        booking[Save the booking] --> outbox[(outbox_events)]
    end
    outbox --> publisher[Publisher<br/>every 0.5 s] --> kafka{{Kafka}} --> known
    subgraph receiver["Receiver: one transaction"]
        known{Event ID in<br/>processed_events?} -- new --> work[Save the alert<br/>and the event ID]
        known -- known --> skip[Skip it]
    end
```

1. The event is a row in `outbox_events`, saved in the same transaction as the booking.
2. A publisher reads up to 100 waiting rows every half second, sends them, and then deletes them. A PostgreSQL advisory lock lets only one copy of a service send at a time, which keeps the order.
3. If Kafka is down, the rows wait. Booking still works.
4. A crash after sending but before deleting sends an event twice. This is **at-least-once** delivery.
5. The receiver notes the event ID and does its work in one transaction. A known ID is skipped, so an event has its effect **exactly once**.
6. An event that fails is tried three more times, one second apart. Then it moves to a dead-letter topic ending in `-dlt`, so it does not block the others. If the database is down, the receiver waits instead, because the event is not at fault.

### Keeping clinics apart

- The clinic ID comes only from the signed token, never from a URL or request body.
- In scheduling, patient, billing and notification, entities carry `@TenantId`. Hibernate then adds the clinic to every query and insert.
- Identity filters by clinic in its queries itself, because login must find a user before a clinic is known.
- For Kafka events there is no login, so `TenantContext` sets the clinic from the event.
- Another clinic's record looks missing (404), which does not reveal that it exists.
- Foreign keys include the clinic ID, so the database refuses rows that mix two clinics.

### Login

| Token | Lasts | Where it lives | Why |
| --- | --- | --- | --- |
| Access token (JWT) | 15 minutes | Browser memory | Harmful scripts cannot find it in browser storage |
| Refresh token (random, not a JWT) | 7 days | `HttpOnly`, `Secure`, `SameSite=Strict` cookie | Scripts cannot read it, other sites cannot send it |

- Identity signs the JWT with a **private RSA key** that only it has. It contains user ID, clinic ID and role.
- The gateway and the services fetch the **public key** from identity (`/oauth2/jwks`) and keep it. They can check a token but never create one.
- If identity is down, nobody can sign in, but signed-in people can work until their token runs out.
- The database stores only a SHA-256 hash of the refresh token. Changing a password or deactivating a person deletes their refresh tokens.
- Passwords are hashed with BCrypt. After 10 wrong ones, an email is blocked for 15 minutes.
- New staff get a temporary password and must change it before anything else opens.

### Invoices

- One invoice per appointment and one payment per invoice, both enforced by unique rules.
- Each clinic counts its own invoice numbers. One SQL statement adds 1 and returns the number, so two visits ending together never share one, and a rollback leaves no gap.
- A payment must match the current total, and `@Version` catches changes made at the same moment.

### Errors

Every error has the same shape: `status`, `code`, `message` and `fieldErrors`. The website shows the message and marks the fields. Unexpected errors are logged in full, but the user only sees "Something went wrong".

## Frontend

The website is a React single-page app, sorted by feature: `auth`, `appointments`, `patients`, `visits`, `billing`, `staff`, `doctors`, `settings` and `dashboard`.

- **All server calls live in one file**, `src/app/api.ts`, written with RTK Query. It caches answers and gives each page its loading and error state.
- **Tags keep pages fresh.** Booking an appointment marks `Appointments` and `Slots` as old, so lists on screen reload by themselves.
- **Login state is a small Redux slice** with the token and the user, kept only in memory. After a page reload, the refresh cookie brings the login back.
- **Quiet renewal.** When a request gets 401, the app fetches a new token and repeats the request once. If several requests fail together, they share one renewal.
- **Pages by role.** `RequireLogin` sends people away from pages that are not for their role. This is only for comfort, because the real check is in the backend.
- **Alerts by polling.** The bell asks for new alerts every 30 seconds, which is simple and enough here.

Locally, Vite forwards `/api` to the gateway. Once live, a small Cloudflare function does the same. The browser sees one address, so the `SameSite=Strict` cookie works.

## Docker

One [Dockerfile](../backend/Dockerfile) builds all six images, and one [Compose file](../deploy/docker-compose.yml) runs the whole backend.

### The image

| Line | Why |
| --- | --- |
| `FROM eclipse-temurin:21-jre-alpine` | Only what is needed to run Java, not to build it. Smaller, with less to attack |
| `ARG MODULE` | The same recipe for every service, chosen at build time |
| `COPY ${MODULE}/target/… app.jar` | Maven builds the jar before. With no `RUN` step, an Arm image can be built on any machine |
| `USER 1000` | The app does not run as root |
| `-XX:MaxRAMPercentage=60` | Java uses 60% of the container's limit for its heap and leaves room for the rest |
| `-Dsun.net.inetaddr.ttl=1` | A restarted container can get a new address. Java forgets the old one after 1 second instead of 30 |

### Three ways to run it

| Command | Runs in Docker | For |
| --- | --- | --- |
| `docker compose up -d` and `run-local` | PostgreSQL and Kafka only | Writing code |
| `run-with-monitoring.sh` | The whole backend and monitoring | Seeing it as on the server |
| `deploy/update.sh <commit>` | The same, from published images | The real server |

### How Compose starts the parts

1. PostgreSQL and Kafka start and must pass their health checks.
2. A short helper container, `databases`, creates one database and one login per service. Then it stops, which is why it shows "Exited".
3. The five services start. Each runs its own Flyway migrations and then answers `/health`.
4. Caddy waits until the gateway is healthy.
5. `update.sh` starts monitoring last, so a problem there never stops a release.

### Network, data and secrets

- **Network:** containers find each other by name, such as `kafka:9092`. On the server only Caddy is open to the internet, on ports 80 and 443. Grafana listens only on the server itself.
- **Volumes:** database, Kafka, certificates, backups and monitoring data live in named volumes. They survive when a container is replaced.
- **Secrets:** `setup.sh` creates random passwords and the RSA key in `deploy/.env`, which Git ignores. Each service gets only its own.
- **Limits:** each service may use 512 MB (the gateway 384 MB), so one leak cannot take the whole server.
- **Backups:** a container dumps every database each night at 23:45 in India and keeps 7 days. `restore.sh` brings one back.

## GitHub Actions

Three [workflows](../.github/workflows): one tests, one releases, one checks that the server is up.

```mermaid
flowchart LR
    pr[Pull request] --> checks[5 checks,<br/>side by side] --> dev[Merge into dev] --> main[Merge into main,<br/>checks run again]
    main --> images[Build Arm images,<br/>store in GHCR] --> update[Update the server<br/>over SSH] --> healthy{All healthy?}
    healthy -- yes --> live[New version is live]
    healthy -- no --> previous[Back to the<br/>previous version]
```

The release to a server has not been used yet. Without the `DEPLOY_HOST` setting, the workflow only builds the images.

### `ci.yml`: five jobs on every pull request and every push to `dev` or `main`

| Job | What it proves |
| --- | --- |
| Backend build and tests | All services build, and their tests pass against real PostgreSQL and Kafka |
| Frontend lint, tests and build | Types, code style and page tests are fine |
| Full demo run in a browser | Playwright clicks through a patient's way from booking to paid invoice |
| Server setup | The real Docker setup starts, only the gateway is public, and no service can open another's database. Nothing is lost when Kafka and four services are stopped in turn. A backup can be restored and a broken version is rolled back |
| Monitoring | Alert rules pass their tests, every dashboard panel has data, and a stopped service leads to a message |

### `release.yml`: after the tests pass on `main`

1. Builds the jars and one Arm image per service, tagged with the commit. The tag shows exactly which code is running.
2. Pushes the images to GitHub's registry (GHCR).
3. Connects to the server with SSH and runs `deploy/update.sh <commit>`.
4. If the services do not become healthy, the script starts the previous version again.

### `uptime.yml`: every 30 minutes

It asks the server for `/health` from outside. A dead server cannot report itself, so this check has to live elsewhere. A failed run sends an email.

## Monitoring

Prometheus collects numbers from 8 places every 15 seconds. Grafana shows them, and Alertmanager sends a message when something needs a person.

```mermaid
flowchart LR
    services[Gateway and 5 services<br/>/actuator/prometheus] --> prometheus[(Prometheus)]
    database[postgres-exporter] --> prometheus
    server[node-exporter<br/>CPU, memory, disk, backup] --> prometheus
    prometheus --> grafana[Grafana]
    prometheus -- "a rule is broken" --> alertmanager[Alertmanager] --> telegram([Telegram])
```

1. Spring Boot Actuator and Micrometer count requests, memory, database connections and Kafka events inside each service.
2. Each service offers these numbers at `/actuator/prometheus`. That page is not reachable from the internet.
3. Prometheus comes and collects them (it pulls, the services do not push) and keeps up to 30 days.
4. It checks the alert rules every 15 seconds. Most rules must stay broken for a set time before they fire, so a restart causes no alarm.
5. Alertmanager groups the same problem from several services into one Telegram message, and sends "Solved" at the end.

The data source, dashboard and rules are files in [`deploy/monitoring`](../deploy/monitoring). A new server therefore has the same dashboard without any clicking.

### What we watch

| Area | Numbers | What they tell |
| --- | --- | --- |
| Requests | Per second, share of errors, time within which 95% are answered, slowest addresses | Whether users have a good experience |
| Business | Bookings per minute, bookings turned away, failed logins | Whether the app is really used, and whether someone tries passwords |
| Events | Waiting in the outbox, age of the oldest, not yet read, set aside | Whether Kafka and the receivers keep up |
| Services | Memory after cleanup, CPU, database connections, circuit breaker state | Leaks, overload, slow queries |
| Server | CPU, memory, disk, database size, age of the last backup | Whether the machine will last |

Two numbers are our own code: events waiting in the outbox with their age, and events set aside. Booking still works while Kafka is down, so without them nobody would notice that alerts and invoices are late.

### The alerts

| Alert | Fires when | For |
| --- | --- | --- |
| ServiceDown | A service does not answer Prometheus | 2 min |
| ManyErrors | More than 5% of requests fail with 5xx | 5 min |
| SlowAnswers | 1 in 20 requests takes over 1 second | 10 min |
| NoFreeDatabaseConnection | Requests wait for a connection | 2 min |
| MemoryAlmostFull | Over 85% of memory used after cleanup | 10 min |
| EventsNotSent | The oldest outbox event is over 60 seconds old | 2 min |
| EventsNotRead | A service is over 100 events behind | 5 min |
| EventSetAside | Any event went to a dead-letter topic in the last hour | at once |
| DatabaseDown | PostgreSQL does not answer | 1 min |
| DiskAlmostFull | Under 15% free | 10 min |
| ServerMemoryLow | Under 10% free | 10 min |
| BackupMissing | The last backup is over 26 hours old | at once |
| NoBackupYet | No backup exists | 26 hours |
| MonitoringBlind | The database or server numbers are missing | 10 min |

## Testing

Tests use the real PostgreSQL and a real Kafka started inside the test, not stand-ins, because most of the risk is in how these behave.

| Level | Tool | Example |
| --- | --- | --- |
| Rules in one class | JUnit | Slot times with breaks and buffers |
| One service with its database | Spring Boot Test, MockMvc | 50 bookings for one slot at once, exactly one succeeds |
| Clinic separation | The same | Log in as one clinic, try to read and change another's data |
| Agreement between services | Shared JSON examples | The sender produces, and the receiver reads, the same event |
| Website | Vitest, Testing Library | Pages work with the answers of the API |
| Whole app | Playwright | From booking to paid invoice in a real browser |
| Whole server | Shell scripts in CI | Stop Kafka, keep booking, and check that every alert arrives afterwards |

The load test, its results and what it uncovered are in [architecture.md](architecture.md#load-test).

## Trade-offs and limits

| Decision | Gain | Price |
| --- | --- | --- |
| Events by default | A stopped service does not stop the others | Lists are right a moment later, not at once (eventual consistency) |
| Outbox table | No lost events | One more table per service, up to half a second of delay |
| Copies of patient names | No call needed to show a list | A corrected name arrives a moment later |
| Five databases on one PostgreSQL server | Real separation at no cost | That server is a single point of failure |
| JWT checked without asking identity | Fast, and works while identity is down | A deactivated person can go on for up to 15 minutes |
| No Kubernetes, Eureka or config server | Much less to run, because Compose finds services by name | Would be needed for several machines |
| Numbers and alerts, but no log search or tracing | Fewer parts on a small server | Logs are searched by request ID on the machine |

- Every part runs once, so a restart means a short gap.
- The count of wrong passwords is in memory and starts again after a restart.
- Backups are on the same server as the data.
- Real patient data would first need a security, consent and legal review.
