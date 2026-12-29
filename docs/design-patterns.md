# Design patterns

Every pattern in this project, the problem it solves here, and where to find it in the code. How the parts work together is in the [technical guide](technical-guide.md).

- [Architecture](#architecture)
- [Events between services](#events-between-services)
- [Staying up when something fails](#staying-up-when-something-fails)
- [Data and simultaneous changes](#data-and-simultaneous-changes)
- [Classes and objects](#classes-and-objects)
- [Security](#security)
- [Website](#website)
- [Running it](#running-it)
- [Three patterns in code](#three-patterns-in-code)
- [Patterns left out on purpose](#patterns-left-out-on-purpose)

"(Spring)" or another library name in brackets means that the library brings the pattern and we use it.

## Architecture

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Microservices, split by business area** | One big app fails, grows and is released as a whole | Five services, each with one job: identity, scheduling, patient, billing, notification | [backend](../backend) |
| **Database per service** | With shared tables, a change in one service breaks another | Each service has its own database and login, and CI proves that it cannot open another's | [create-databases.sh](../deploy/postgres/create-databases.sh) |
| **Monolith first, then split step by step** | Wrong borders are expensive once a network lies between them | A complete modular monolith (`v1.0-monolith`), then one service moved out at a time while the app kept working | Git tags |
| **API gateway** | The browser would have to know every service | One address. Routes by path, stops false tokens, adds the request ID. Paths that are not listed are not reachable | [RouteConfig](../backend/gateway/src/main/java/com/smartclinic/gateway/RouteConfig.java) |
| **Layered architecture** | Web, rules and database code get mixed up | `controller` → `service` → `repository` in every service | [scheduling](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling) |
| **Multi-tenancy with a clinic column** | Many clinics share the app, and one forgotten filter would leak data | Hibernate adds the clinic to every query and insert. The clinic comes only from the token or the event. Identity filters in its own queries | [TenantResolver](../backend/common/src/main/java/com/smartclinic/common/tenant/TenantResolver.java) |
| **Service chassis (shared library)** | Login checks, errors and events would be written five times | The `common` module holds them, without any business rules | [common](../backend/common) |

## Events between services

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Publish and subscribe** | The sender should not know or wait for everyone who is interested | Kafka topics. Each service reads with its own consumer group, so each gets every event | [SchedulingListener](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/messaging/SchedulingListener.java) |
| **Transactional outbox** | A crash between "save" and "send" loses the event | The event is saved in a table in the same transaction, and a background job sends it | [Outbox](../backend/common/src/main/java/com/smartclinic/common/messaging/Outbox.java), [OutboxPublisher](../backend/common/src/main/java/com/smartclinic/common/messaging/OutboxPublisher.java) |
| **Idempotent consumer** | Kafka can deliver an event twice, which would create two invoices | The event ID and the work are saved in one transaction. A known ID is skipped | [EventReceiver](../backend/common/src/main/java/com/smartclinic/common/messaging/EventReceiver.java), [ProcessedEvents](../backend/common/src/main/java/com/smartclinic/common/messaging/ProcessedEvents.java) |
| **Dead-letter topic** | One bad event blocks all events behind it | After three more tries it moves to a topic ending in `-dlt`, and an alert fires | [KafkaErrorConfig](../backend/common/src/main/java/com/smartclinic/common/messaging/KafkaErrorConfig.java) |
| **Event-carried state transfer** | Showing a list would need a call to another service for each name | Scheduling and billing keep a small copy of each patient, updated by events | [PatientRefService](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/service/PatientRefService.java) |
| **Choreography** | One visit passes through four services without a shared transaction | Each service does its step and sends an event, and the next one reacts. There is no central coordinator | [BillingEventHandler](../backend/billing-service/src/main/java/com/smartclinic/billing/service/BillingEventHandler.java) |
| **Contract test** | The sender changes an event and the receiver breaks unnoticed | Both test against the same example JSON, so the build fails first | [event-contracts](../backend/event-contracts) |
| **Correlation ID** | One click leaves traces in several logs | The gateway gives each request an ID. It goes along in HTTP headers, Kafka headers and every log line | [RequestIdFilter](../backend/common/src/main/java/com/smartclinic/common/web/RequestIdFilter.java) |

## Staying up when something fails

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Timeout** | A slow service makes the caller slow too | 1 second to connect, 2 seconds to answer | [application.yml](../backend/scheduling-service/src/main/resources/application.yml) |
| **Retry** | A short network hiccup becomes an error for the user | One more try after 0.1 seconds. A clear "no", such as 404, is not repeated | [PatientDirectory](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/PatientDirectory.java) |
| **Circuit breaker** | Calling a dead service again and again wastes time | When half of the last calls failed, no calls are made for 15 seconds (Resilience4j) | [PatientDirectory](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/PatientDirectory.java) |
| **Fallback** | The user would see a technical error | A clear message to try again shortly. Known patients can still be booked | [PatientDirectory](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/PatientDirectory.java) |
| **Limit on attempts** | Someone tries many passwords | After 10 wrong passwords, an email is blocked for 15 minutes | [LoginLimiter](../backend/identity-service/src/main/java/com/smartclinic/identity/service/LoginLimiter.java) |
| **Health check** | Traffic reaches a service that is not ready | Docker asks `/health`, and the release waits for the answer | [HealthController](../backend/common/src/main/java/com/smartclinic/common/health/HealthController.java) |

## Data and simultaneous changes

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Repository** | SQL is spread over the business code | Interfaces for each entity (Spring Data) | [AppointmentRepository](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/repository/AppointmentRepository.java) |
| **Unit of work** | Half of a change is saved | `@Transactional`: the booking, the slot and the event are saved together or not at all (Spring) | [AppointmentService](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/service/AppointmentService.java) |
| **Data transfer object (DTO)** | Entities in the API reveal internal fields and tie the API to the tables | Records for each request and answer | [AppointmentResponse](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/dto/AppointmentResponse.java) |
| **Atomic conditional update** | Two people book the same slot | One `UPDATE … WHERE status = 'OPEN'`. The number of changed rows tells who won | [AppointmentSlotRepository](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/repository/AppointmentSlotRepository.java) |
| **Optimistic lock** | Two people change the same record, and the second overwrites the first | A `@Version` column. The second change fails with a clear message | [Appointment](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/entity/Appointment.java), [Invoice](../backend/billing-service/src/main/java/com/smartclinic/billing/entity/Invoice.java), [Visit](../backend/patient-service/src/main/java/com/smartclinic/patient/entity/Visit.java) |
| **Pessimistic lock** | Two requests create the same missing slots | The doctor's row is locked, but only when slots are missing. Normal reading needs no lock | [DoctorRepository](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/repository/DoctorRepository.java) |
| **Single active worker** | Two copies of a service would send events out of order | A PostgreSQL advisory lock lets one copy send at a time | [OutboxPublisher](../backend/common/src/main/java/com/smartclinic/common/messaging/OutboxPublisher.java) |
| **Lazy creation** | Creating slots for every doctor and day in advance is wasteful, and wrong after a change of hours | Slots are created when someone first looks at a day | [SlotService](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/service/SlotService.java) |
| **Snapshot** | A new price would change old appointments | The fee is copied into the appointment when it is booked | [Appointment](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/entity/Appointment.java) |
| **Database migrations** | Every machine has slightly different tables | Numbered SQL files that Flyway runs once, in order | [db/migration](../backend/scheduling-service/src/main/resources/db/migration) |

## Classes and objects

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Dependency injection** | Classes that create their own helpers are hard to test and change | Everything comes in through the constructor, even the clock (Spring) | [ClinicSettingsService](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/service/ClinicSettingsService.java) |
| **Singleton** | Creating services for each request is wasteful | One object per service class. They keep no data of a request, so many threads can use them (Spring) | All `@Service` classes |
| **Static factory method** | Constructors have no names, so mistakes are easy | `ApiException.notFound(…)`, `Notification.forUser(…)` and `forRole(…)`, `InvoiceResponse.from(…)` | [ApiException](../backend/common/src/main/java/com/smartclinic/common/exception/ApiException.java), [Notification](../backend/notification-service/src/main/java/com/smartclinic/notification/entity/Notification.java) |
| **Builder** | Objects with many optional parts need long constructors | Building the JWT, the refresh cookie and the security rules (Spring) | [JwtService](../backend/identity-service/src/main/java/com/smartclinic/identity/security/JwtService.java) |
| **Observer** | Booking code should not know about Kafka | `AppointmentService` announces "booked", and `AppointmentEvents` listens and fills the outbox, in the same transaction | [AppointmentEvents](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/messaging/AppointmentEvents.java) |
| **Proxy** | Transactions, retries and remote calls would clutter the code | Spring wraps the class and adds them: `@Transactional`, `@CircuitBreaker`, and the Feign interface that has no code at all | [PatientClient](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/PatientClient.java) |
| **Facade** | Callers should not deal with Feign, retries and error types | `PatientDirectory.find(id)` hides all of it | [PatientDirectory](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/PatientDirectory.java) |
| **Chain of responsibility** | Every request needs the same steps before the controller | Filters in a row: request ID, CORS, token check. Each passes on or stops | [RequestIdFilter](../backend/common/src/main/java/com/smartclinic/common/web/RequestIdFilter.java), [SecurityConfig](../backend/common/src/main/java/com/smartclinic/common/security/SecurityConfig.java) |
| **Execute around** | Set up and clean up are forgotten in one of many places | `EventReceiver.receive(message, work)` sets the clinic, opens the transaction, checks for duplicates, runs the work and cleans up | [EventReceiver](../backend/common/src/main/java/com/smartclinic/common/messaging/EventReceiver.java), [TenantContext](../backend/common/src/main/java/com/smartclinic/common/tenant/TenantContext.java) |
| **Rich entity with guarded states** | Any code could set any status | The status has no setter. `checkIn()`, `cancel()` and `complete()` check the rule themselves | [Appointment](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/entity/Appointment.java) |
| **Value object** | Loose values are passed around and changed by accident | Records that cannot change: events, `CurrentUser`, `MonthRange` | [MonthRange](../backend/common/src/main/java/com/smartclinic/common/MonthRange.java) |
| **Pure function** | Rules mixed with database access are hard to test | Slot times are calculated from plain values, without database or clock | [SlotCalculator](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/service/SlotCalculator.java) |
| **Central error handler** | Each controller would build its own error answer | One class turns all errors into the same format | [GlobalExceptionHandler](../backend/common/src/main/java/com/smartclinic/common/exception/GlobalExceptionHandler.java) |

## Security

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Access and refresh token** | A long-lived token is dangerous when stolen, a short one logs people out | 15 minutes in browser memory, plus 7 days in a cookie that scripts cannot read | [AuthController](../backend/identity-service/src/main/java/com/smartclinic/identity/controller/AuthController.java) |
| **Sign with a private key, check with a public key** | With a shared secret, every service could create logins | Only identity can sign. The others fetch the public key and check | [JwtService](../backend/identity-service/src/main/java/com/smartclinic/identity/security/JwtService.java), [JwksConfig](../backend/common/src/main/java/com/smartclinic/common/security/JwksConfig.java) |
| **Token relay** | A call between services loses who the user is | The Feign call carries the user's own token, so the same rules apply | [ForwardLogin](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/client/ForwardLogin.java) |
| **Role-based access** | Each role may do only its part | `@PreAuthorize` on the endpoints | [AppointmentController](../backend/scheduling-service/src/main/java/com/smartclinic/scheduling/controller/AppointmentController.java) |
| **Checks at every level** | One mistake opens everything | The gateway checks the token, the service checks it again with the role, Hibernate filters the clinic, and foreign keys include the clinic | [GatewaySecurityConfig](../backend/gateway/src/main/java/com/smartclinic/gateway/GatewaySecurityConfig.java) |

## Website

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **One store, one-way data flow** | Pages disagree about who is logged in | A Redux store. Pages read from it, and only actions change it | [sessionSlice.ts](../frontend/smart-clinic-ui/src/features/auth/sessionSlice.ts) |
| **Cache with tags** | After a change, other lists show old data | A booking marks `Appointments` and `Slots` as old, and lists on screen reload (RTK Query) | [api.ts](../frontend/smart-clinic-ui/src/app/api.ts) |
| **Decorator** | Every request would need code for an expired login | `sendAndRenew` wraps the normal `send`, renews the token on 401 and repeats the request | [api.ts](../frontend/smart-clinic-ui/src/app/api.ts) |
| **Single flight** | Five requests fail together and start five renewals | They share one promise | [api.ts](../frontend/smart-clinic-ui/src/app/api.ts) |
| **Route guard** | People open pages that are not for them | `RequireLogin` wraps the routes and checks login and role | [RequireLogin.tsx](../frontend/smart-clinic-ui/src/features/auth/RequireLogin.tsx) |
| **Polling** | New alerts should appear without reloading | The bell asks every 30 seconds | [NotificationMenu.tsx](../frontend/smart-clinic-ui/src/components/NotificationMenu.tsx) |

## Running it

| Pattern | Problem | How it is done here | Where |
| --- | --- | --- | --- |
| **Settings outside the code** | Passwords and addresses differ on each machine | Environment variables with defaults for local work. Secrets are in `.env`, which Git ignores | [docker-compose.yml](../deploy/docker-compose.yml) |
| **Immutable image** | "It works on my machine" | Each release is an image tagged with its commit, and is never changed afterwards | [release.yml](../.github/workflows/release.yml) |
| **Automatic rollback** | A broken release stays online | If the services do not become healthy, the previous version starts again | [update.sh](../deploy/update.sh) |
| **Init container** | Services start before their databases exist | A short container creates them, and the services wait for it to finish | [docker-compose.yml](../deploy/docker-compose.yml) |
| **Reverse proxy** | Every service would need HTTPS | Caddy handles HTTPS and passes requests to the gateway | [Caddyfile](../deploy/caddy/Caddyfile) |
| **Metrics by pull, alerts by rule** | Problems are noticed only when a user complains | Prometheus collects numbers, and rules send a message | [alerts.yml](../deploy/monitoring/alerts.yml) |

## Three patterns in code

**Atomic conditional update.** The database decides who gets the slot:

```java
if (slotRepository.take(slotId, CurrentUser.get().clinicId()) == 0) {
    throw justTaken();      // someone else was faster
}
```

**Idempotent consumer.** The ID and the work share one transaction. If the work fails, the ID is forgotten too, and the event is tried again:

```java
TenantContext.runAs(event.clinicId(), () -> transaction.executeWithoutResult(status -> {
    if (processedEvents.add(event.id())) {      // false when the ID is already known
        work.accept(event);
    }
}));
```

**Single flight.** The first failed request starts the renewal, and the others wait for the same one:

```ts
renewal ??= renew(store, options).finally(() => {
  renewal = null;
});
return (await renewal) ? send(args, store, options) : result;
```

## Patterns left out on purpose

| Pattern | Why not |
| --- | --- |
| Saga with compensation | No step has to be undone when a later one fails. A failing step is tried again and then reported |
| CQRS, event sourcing | Reading and writing are simple here. The tables are the truth, and events only tell others |
| Service discovery (Eureka), config server | One machine. Docker Compose finds services by name, and settings come from environment variables |
| Shared cache (Redis) | The measured speed is enough, and a cache can show old data |
| Database per clinic | Stronger separation, but every clinic would add migrations and connections |
