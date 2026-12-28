# Architecture

How the Smart Clinic Platform works, and why it is built this way.

## The parts

```mermaid
flowchart TB
    browser([Browser]) --> gateway[Gateway]
    gateway --> identity[Identity]
    gateway --> scheduling[Scheduling]
    gateway --> patient[Patient]
    gateway --> billing[Billing]
    gateway --> notification[Notification]
    scheduling -. "one direct call (Feign)" .-> patient
    identity --> kafka{{Kafka}}
    scheduling <--> kafka
    patient <--> kafka
    billing <--> kafka
    kafka --> notification
```

| Service | Owns | Hears about |
| --- | --- | --- |
| Identity | Clinics, staff, logins | – |
| Scheduling | Working hours, leave, slots, appointments | New staff, new patients, completed visits |
| Patient | Patients, visits, prescriptions | Check-ins |
| Billing | Invoices, payments | New patients, completed appointments |
| Notification | Alerts | Bookings, moves, cancellations, check-ins, invoices, payments |

Every service has its own PostgreSQL database and its own login, so it cannot read the tables of another. All databases run on one PostgreSQL server, because the whole platform has to fit on one free machine.

The gateway turns away false tokens and sends each request to the right service. The small library `common` holds what every service needs: the login check, the clinic filter, the error format, and sending and receiving events.

## From check-in to payment

```mermaid
sequenceDiagram
    actor R as Receptionist
    actor D as Doctor
    participant S as Scheduling
    participant P as Patient
    participant B as Billing
    participant N as Notification
    R->>S: Check in
    S-)P: AppointmentCheckedIn
    S-)N: AppointmentCheckedIn
    N--)D: "Asha has arrived"
    D->>P: Write the note, complete the visit
    P-)S: VisitCompleted
    S-)B: AppointmentCompleted
    B-)N: InvoiceDrafted
    N--)R: "Invoice ready for Asha"
    R->>B: Record the payment
    B-)N: InvoicePaid
```

Open arrows are events through Kafka. Each service only knows its own step, so billing can be stopped without stopping the doctor.

## Events are never lost

```mermaid
flowchart LR
    subgraph one["One transaction"]
        change[Save the booking] --> outbox[(outbox_events)]
    end
    outbox --> publisher[Publisher] --> kafka{{Kafka}} --> receiver
    subgraph two["One transaction"]
        receiver[Receiver] --> known{Event ID<br/>known?}
        known -- no --> work[Save the alert<br/>and the event ID]
    end
    known -- yes --> skip[Skip]
```

1. A service saves an event in `outbox_events` together with the change. A booking that fails leaves no event.
2. The publisher sends waiting events and then deletes them. While Kafka is down they wait, and booking still works.
3. The receiver saves its work and the event ID together. An event that arrives twice has one effect.
4. An event that cannot be handled is tried three more times and then moved to a topic that ends in `-dlt`, so it does not hold up the others. If the database is down, the receiver waits instead.

Events about the same appointment, patient, invoice or staff member share a key, so Kafka keeps them in order. The examples in [`backend/event-contracts`](../backend/event-contracts) are checked by the sender's and the receiver's tests, so a change that would break another service fails a build.

## The one direct call

A receptionist often books seconds after adding a patient, before the event has arrived. Scheduling then asks the patient service through OpenFeign, with the user's own login, so the same clinic and role rules apply.

Resilience4j limits the call: at most 2 seconds, one more try, and after repeated failures no calls for 15 seconds. Known patients can be booked even when the patient service is down.

## No double booking

Booking changes the slot from open to booked in one database statement that only succeeds while the slot is open. When two people are at the same moment, the database lets one of them through and the other gets "This slot was just taken". A unique rule on the appointment's slot backs it up.

`AppointmentTest` sends 50 bookings for one slot at once. The load test does it with 200.

## Clinics are kept apart

- The clinic ID comes only from the signed login token, never from a URL or a request body.
- Hibernate adds it to every query on tables with clinic data (`@TenantId`).
- Another clinic's record looks missing (404), so its existence is not revealed.
- The database itself refuses records that mix two clinics.

Each service has tests that log in as one clinic and try to read and change the data of another.

## Logins

Identity signs tokens with a private key that no other service has. The others check them with the public key and keep that key for a while. When identity is down, nobody can log in, but people who are signed in can go on working for up to 15 minutes.

Access tokens last 15 minutes and stay in the browser's memory. A refresh token lasts 7 days, sits in a cookie that scripts cannot read, and is stored only as a hash. After 10 wrong passwords, an email is blocked for 15 minutes.

## Monitoring

```mermaid
flowchart LR
    services[Gateway and services] --> prometheus[(Prometheus)]
    database[PostgreSQL] --> prometheus
    server[CPU, memory, disk, backup] --> prometheus
    prometheus --> grafana[Grafana dashboard]
    prometheus -- "a rule is broken" --> alertmanager[Alertmanager] --> phone([Telegram])
    github[GitHub, every 30 minutes] -. "is the server there?" .-> services
```

Every service counts its requests, errors, database connections, memory and events with Micrometer. Prometheus collects the numbers every 15 seconds and keeps them for up to 30 days.

Two numbers come from our own code, because the ready-made ones miss them:

- **Events waiting in the outbox, and the age of the oldest.** Booking works while Kafka is down, so nobody would notice that alerts and invoices are late.
- **Events set aside** after three failed tries.

[The alerts](../deploy/monitoring/alerts.yml) are only about things a person has to act on, and each says what to look at first. A restart does not set one off. The rules have tests, and CI stops a service and waits for the message.

To follow a single request, search the logs for its request ID, which also travels with events.

## Load test

[`load-test/booking.mjs`](../load-test/booking.mjs), 50 people working at once for 30 seconds each:

| Request | Per second | Half within | 95% within | Failed |
| --- | --- | --- | --- | --- |
| Book an appointment | 134 | 363 ms | 572 ms | 0 of 4,041 |
| See the free times of a day (286 slots) | 214 | 220 ms | 381 ms | 0 of 6,455 |
| Search patients | 473 | 100 ms | 179 ms | 0 of 14,230 |

Afterwards, all 4,870 confirmed bookings were saved, and all 4,870 alerts had reached the doctors through Kafka. When 200 people wanted the same time, one got it and 199 were told that it is taken.

Everything ran on one machine with 2 CPU cores (2.1 GHz): all services, PostgreSQL, Kafka and the test itself. The numbers show how the parts behave together, not the limit of a larger setup.

**What it uncovered:** the first run managed only 13 views of free times per second, with half of them taking over 3 seconds. The code read the clinic's settings once per slot, and locked the doctor even when nothing had to be created. Reading the settings once and locking only when slots are missing made it about 12 times faster in a repeated run. `ScheduleTest` now counts the database queries, so the problem cannot return unnoticed.

## Decisions and their price

| Decision | Why | Price |
| --- | --- | --- |
| Finish one application first, then split it (tag `v1.0-monolith`) | The borders between the parts were clear and tested before a network came between them | Some code was moved twice |
| Events by default, one direct call | A stopped service does not stop the others | Lists are up to date a moment later, not at once |
| Outbox instead of sending to Kafka directly | A crash cannot save a booking and lose its event | One more table per service and up to half a second of delay |
| Copies of patient names in other services | Showing a day's appointments needs no other service | A corrected name arrives a moment later |
| Several databases on one server | Real separation at no cost | The server is a single point of failure |
| Numbers and alerts, but no central log search or tracing | All parts log on one machine, and the request ID links them | Would have to be added for several machines |
| No Eureka, config server or Kubernetes | Docker Compose already finds services by name, and there is one machine | Would have to be added for several machines |

## Known limits

- Every part runs once. With several copies, the outbox already sends from only one of them at a time, but the login limit would have to move out of memory.
- Backups are kept on the same server.
- Real patient data needs a security, consent and legal review first. The demo uses made-up people.
