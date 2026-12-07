# Investment Application Approval Service

A backend service and web UI for creating **Investment Applications (IAs)** and approving or rejecting them.
The number of approvals an IA needs depends on its amount: `required approvers = ceil(amount / 1000)`.

| Part     | Stack                                                                                       |
|----------|---------------------------------------------------------------------------------------------|
| Backend  | Java 25, Spring Boot 4.1, Spring Security, Spring Data JPA, Flyway, PostgreSQL 17, springdoc |
| Frontend | React 19, TypeScript, Vite, React Router, TanStack Query                                     |
| Delivery | Docker (multi-stage, non-root images), docker compose                                       |
| Tests    | JUnit 5, Testcontainers (real PostgreSQL), MockMvc, Vitest, Testing Library                 |

---

## Quick start

Requires only Docker.

```bash
docker compose up --build
```

If a port is already taken, change the host ports: `FRONTEND_PORT=3001 BACKEND_PORT=18080 DB_PORT=15432 docker compose up --build`.

| What                         | URL                                          |
|------------------------------|----------------------------------------------|
| Web UI                       | http://localhost:3000                        |
| Swagger UI (API docs)        | http://localhost:8080/swagger-ui.html        |
| OpenAPI JSON                 | http://localhost:8080/v3/api-docs            |
| Health (public)              | http://localhost:8080/actuator/health        |
| Prometheus metrics (login)   | http://localhost:8080/actuator/prometheus    |

**Demo users.** The password for every user is `password`. They exist only when the `demo` Spring profile is active, which compose turns on.

| User    | Roles                  | Good for trying                                        |
|---------|------------------------|--------------------------------------------------------|
| `alice` | REQUESTER              | Creating IAs, seeing only your own                     |
| `bob`   | REQUESTER              | Checking that you cannot see alice's IAs               |
| `carol` | APPROVER               | Approving or rejecting                                 |
| `dave`  | APPROVER               |                                                        |
| `erin`  | APPROVER               | (3 approvers, so an IA up to 3,000 can be fully approved) |
| `frank` | REQUESTER + APPROVER   | Segregation of duties: cannot approve own IA           |

A quick tour: log in as `alice` and create an IA of 1,500 (it needs 2 approvals). Then log in as `carol` and approve it (still pending, 1/2). Then log in as `dave` and approve it: it becomes approved, and `docker compose logs backend` shows the `investment-application.approved` event.

### Try the API with curl

```bash
curl -u alice:password -H 'Content-Type: application/json' \
  -d '{"title":"Laptops","description":"Refresh","amount":1500,"currency":"EUR","categoryCode":"IT","costCenterCode":"IT-100"}' \
  http://localhost:8080/api/v1/applications

curl -u carol:password -H 'Content-Type: application/json' \
  -d '{"decision":"APPROVE","comment":"Within budget"}' \
  http://localhost:8080/api/v1/applications/1/decisions

curl -u carol:password 'http://localhost:8080/api/v1/applications?status=PENDING&page=0&size=20'
```

---

## Development setup

Prerequisites: JDK 25+, Node 22+, Docker (for the database and for the integration tests).

```bash
# 1. Database only
docker compose up -d db

# 2. Backend on :8080, with demo users
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo

# 3. Frontend on :5173. Vite forwards /api to :8080.
cd frontend
npm install
npm run dev
```

### Tests

```bash
cd backend && ./mvnw verify     # 49 tests. Docker must be running (Testcontainers starts PostgreSQL).
cd frontend && npm test         # 12 tests (Vitest + Testing Library)
cd frontend && npm run build    # type-check + production build
```

What the tests cover:

| Test | Level | What it proves |
|------|-------|----------------|
| `ApprovalPolicyTest` | unit | The `ceil(amount/1000)` rule at its edges: 1000 → 1, 1000.01 → 2, 0.01 → 1. Zero and negative amounts are refused. |
| `InvestmentApplicationTest` | unit | The state machine: pending until the last approval, one rejection is final, no deciding on your own IA, no deciding twice, no decisions after a final status. |
| `InvestmentApplicationApiTest` | integration (HTTP + PostgreSQL) | Authentication (401, no browser login pop-up), role rules (403), validation errors per field, cost center must match category, visibility (requesters see only their own IAs, 404 for others), filtering and paging, the full approve and reject flows, exactly one outbox event per final status, and the event surviving a broker outage. |
| `ConcurrentDecisionTest` | integration | Three approvers approve an IA that needs 2 approvals at the same moment. Exactly 2 succeed, 1 gets a conflict, and exactly 1 event is created. *If you remove the row lock, this test fails: all 3 decisions are stored.* |
| `ErrorHandlingTest` | integration (real HTTP server) | An unexpected exception reaches the client as `500` with no exception details, not as `403`. MockMvc skips the servlet's error forward, so this test calls a real server on a random port. |
| `ApplicationForm.test.tsx` | component | Cost centers are filtered by category and reset when the category changes, the approvals preview, client-side validation, the submitted payload, and server field errors. |

---

## Architecture

```
backend/src/main/java/com/example/investmentapproval
├── controller/   REST endpoints. HTTP concerns only: status codes, @Valid, @PreAuthorize role checks.
├── service/      Use cases and transactions, visibility rules, reference-data checks, metrics and logs.
├── domain/       JPA entities and the approval rules (InvestmentApplication, ApprovalPolicy).
├── repository/   Spring Data repositories, the row-locking query, list filters (Specifications).
├── dto/          Request and response records, plus the entity → DTO mapper.
├── exception/    Domain exceptions, and GlobalExceptionHandler, which turns them into RFC 9457 Problem Details.
├── security/     Roles, CurrentUser, 401/403 handlers.
├── messaging/    Transactional outbox: OutboxWriter, OutboxRelay, EventPublisher (+ logging implementation).
└── config/       Security, OpenAPI, scheduling, clock, typed properties.
```

The code is organized by layer, as you'd expect in a service of this size. The business rules are in the domain model, not in the service:
`InvestmentApplication.recordDecision(...)` is the only place that changes an IA's status. That keeps the rules in one
place and lets them be unit tested without Spring.

### Request flow for a decision

```
POST /api/v1/applications/{id}/decisions
  → Spring Security: Basic auth, then @PreAuthorize("hasRole('APPROVER')")
  → InvestmentApplicationService.decide()                     [one transaction]
      → repository.findByIdForUpdate(id)                      SELECT ... FOR UPDATE (serializes decisions on this IA)
      → visibility check                                      (404 if the user may not see it)
      → application.recordDecision(...)                       domain rules → 403 or 409, or a new status
      → if final: outboxWriter.applicationFinalized(...)      INSERT into outbox_event, same transaction
  ← 200 with the updated IA and its decision history

OutboxRelay (every 2s, any instance)
  → SELECT unpublished ... FOR UPDATE SKIP LOCKED
  → EventPublisher.publish(event) → mark published
```

### REST API

Errors use `application/problem+json` (RFC 9457). Validation errors include an `errors` map of field to message.

| Method & path | Who | Description |
|---|---|---|
| `POST /api/v1/applications` | REQUESTER | Create an IA. Body: title, description, amount, currency, `categoryCode`, `costCenterCode` (e.g. `"IT"`, `"IT-100"`). The caller is the requester. Returns `201` with a `Location` header. |
| `GET /api/v1/applications?status=&page=&size=` | any user | Newest first. `status` is optional. `size` is 1 to 100 (default 20). Approvers see all IAs, requesters only their own. |
| `GET /api/v1/applications/{id}` | any user | One IA with its decision history. `404` if it does not exist **or** you may not see it. |
| `POST /api/v1/applications/{id}/decisions` | APPROVER | Body `{"decision":"APPROVE"\|"REJECT","comment":"..."}`. `403` on your own IA. `409` if the IA is already final or you already decided. |
| `GET /api/v1/catalog` | any user | Categories with their cost centers (by code), and supported currencies. |
| `GET /api/v1/me` | any user | Username and roles. The UI uses it to check credentials at login. |

The API is versioned in the path (`/api/v1`), so a future incompatible change can be added as `/api/v2` without breaking existing clients.
Responses include `canDecide` (whether the current user may decide now), so the UI never has to repeat the rules.

### Access rules

| Rule | Where it is enforced |
|---|---|
| Every `/api/**` and `/actuator/**` call needs authentication, except health, info and the API docs. Unknown paths are denied. Spring's `/error` page is permitted, so a real 500 is not turned into a 403. | `SecurityConfig` |
| Only REQUESTERs create IAs. Only APPROVERs decide. | `@PreAuthorize` on the controller |
| Requesters see only their own IAs. Approvers see all of them (they are the reviewers). | `InvestmentApplicationService` |
| You may not see an IA → `404`, not `403`, so IDs cannot be probed. | `InvestmentApplicationService` |
| **Segregation of duties:** nobody decides on their own IA, even with both roles (`frank`). | `InvestmentApplication.recordDecision` |
| One decision per approver per IA. | Domain rule, plus a unique constraint in the database |

---

## Design decisions and trade-offs

**Authentication: HTTP Basic with in-memory users, stateless.** The task allows a simple approach, and Basic is the
simplest one that is still real: credentials are checked by Spring Security against BCrypt hashes, with no session and
no cookie. Because there are no cookies, CSRF protection is not needed and is turned off on purpose. Users come from
configuration (`app.security.users`), and **there are no users by default**. The demo users exist only in the `demo`
profile, so a misconfigured deployment cannot be entered with well-known passwords. *Rejected:* JWT with a hand-made
token endpoint. That is more code and more ways to get security wrong, with no benefit in this scope. In production
I would use OIDC (e.g. Keycloak or Entra ID) with `spring-boot-starter-oauth2-resource-server`. Because the rest of the
code only reads roles from Spring Security's `Authentication` (`CurrentUser.from`), only `SecurityConfig` would change.

**Authorization in three layers.** URL rules decide who must log in. `@PreAuthorize` decides which role may call which
operation. Ownership rules (seeing other people's IAs, deciding on your own) depend on data, so they live in the
service and the domain.

**Notification event: transactional outbox with a pluggable publisher.** When an IA becomes final, an `outbox_event`
row is written **in the same transaction** as the status change. A scheduled relay then sends it to an `EventPublisher`.
The implementation included here (`LoggingEventPublisher`) writes the event as a structured log entry.
- *Why not just publish after commit?* If the broker is down, or the process dies between the commit and the publish, the
  event is lost. If you publish before the commit, you can announce a decision that is then rolled back. The outbox
  avoids both problems and is tested: `eventStaysInOutboxWhileBrokerIsDownAndIsDeliveredLater`.
- *Why not RabbitMQ or Kafka right away?* That would add a broker to run, configure and test, while the hard part, not
  losing or duplicating events, is the same either way. Adding Rabbit means one class implementing `EventPublisher` with
  `RabbitTemplate`. Nothing else changes.
- Delivery is **at-least-once**, and each event has a stable `eventId` that consumers use to deduplicate.
  `FOR UPDATE SKIP LOCKED` lets several service instances run the relay safely.

**Concurrency: a pessimistic row lock per IA.** Two approvers approving at the same moment must not both finalize the
IA, or emit two events. `findByIdForUpdate` (`SELECT ... FOR UPDATE`) makes decisions on the same IA run one after the
other. Decisions on *different* IAs don't block each other. I first expected `@Version` (optimistic locking) to be
enough. `ConcurrentDecisionTest` showed it is not: adding a `Decision` row does not change the parent's version, so 3 of
3 concurrent approvals were stored. The lock fixed it. `@Version` stays as a safety net for other updates. A unique
constraint `(application_id, approver)` is the last line of defense.

**Rules in the domain model.** `InvestmentApplication` is a small state machine (`PENDING → APPROVED | REJECTED`). The
service handles transactions and side effects, and the entity decides. *Rejected:* rules spread across the service, which
is harder to test and easier to bypass.

**Required approvals are stored when the IA is created**, not computed on every read. The amount cannot change, so the
value is stable. It also keeps working if the rule changes later (existing IAs keep the rule they were created under).

**Business codes instead of database ids in the API.** Clients send and receive `"IT"` / `"IT-100"`,
not `1` / `101`. Codes are readable in requests, logs and events (the outbox event carries them too),
and they are the same in every environment, while database ids are not. Internally, foreign keys still
use numeric ids.

**The category is not stored on the IA.** The cost center implies it, so storing both would allow inconsistent data.
The request still sends `categoryId`, and the server checks that the cost center belongs to it.

**Schema owned by Flyway, `ddl-auto=validate`.** Hibernate never changes the schema. It only checks that the mapping
matches. The database also has check constraints (positive amount, valid status, `finalized_at` set exactly when the IA is final).

**PostgreSQL in tests (Testcontainers), not H2.** The behaviour that matters here (row locks, `SKIP LOCKED`, Flyway
SQL) is specific to PostgreSQL. With H2, the concurrency test would prove nothing.

**Unexpected errors stay visible.** The servlet container forwards a failed request to Spring
Boot's `/error` page, and Spring Security checks that forward too. If `/error` is not permitted, a
real bug reaches the client as 403 and is hard to diagnose. `/error` is permitted (it never shows stack
traces or exception messages), and `ErrorHandlingTest` checks this against a real server.

**Errors use Problem Details (RFC 9457).** The API answers every error in one format, including 401 and 403 from the
security filters. The web UI sends `X-Requested-With`, so the 401 has no `WWW-Authenticate` challenge, which would
open the browser's own login dialog. Other clients get the standard challenge.

**Frontend: React Query for server state, no global state library.** All data comes from the server. React Query
handles caching, loading and error states, and refreshes lists after changes. The form is a component without data
fetching of its own, so it can be tested without network mocks. nginx serves the app and proxies `/api`, so the browser
sees a single origin (no CORS).

**Kept simple on purpose:** hand-written DTO mapping (no MapStruct), no Lombok (records cover most cases), no
separate API module, no generic "base entity".

---

## Assumptions

1. **Amount thresholds apply in the IA's own currency.** There is no currency conversion, so 1,500 USD and 1,500 EUR
   both need 2 approvals. Currencies are limited to a configured list (`EUR, USD, GBP, CHF, SEK`).
2. **Amount:** greater than 0, at most 2 decimals, at most 13 integer digits. Exactly 1,000.00 needs 1 approval, 1,000.01 needs 2.
3. **The requester cannot approve or reject their own IA**, even if they also have the approver role.
4. **Each approver decides once per IA**, and a decision cannot be changed or withdrawn.
5. **Any approver may approve any IA.** There is no routing to specific approvers, departments or approval levels.
6. **A rejection is final** (one rejection rejects the IA, as the task says), even if some approvals were already given.
   Decisions after a final status are refused with `409 Conflict`.
7. **The comment is optional for both approve and reject**, as written in the task (max 1,000 characters).
8. **Approvers see all IAs. Requesters see only their own.** A user with both roles sees all of them.
9. **IAs cannot be edited, cancelled or deleted** after they are submitted. That keeps the audit trail intact. It is a likely next feature.
10. **Category and cost center codes are stable business keys** (like `IT`, `IT-100`). They do not change once in use.
11. **Categories and cost centers are reference data** loaded by a Flyway migration. In practice they would be synced from an
    ERP or master-data system.
12. **One event per final status** (`investment-application.approved` / `.rejected`). No events for intermediate decisions.
13. **An IA can need more approvals than there are approvers.** The demo has 3 approvers, so an IA above 3,000 cannot
    be fully approved in the demo. A real system would warn about this, or route the IA to a higher authority.

## Known limitations and what I would do next

- **Real identity provider** (OIDC/JWT) instead of in-memory users. With Basic auth, the UI keeps the credentials in
  `sessionStorage` for the length of the tab session. That is acceptable for a demo, but a short-lived token is better.
- **A message broker:** a RabbitMQ or Kafka `EventPublisher`, published outbox rows cleaned up after N days, and a metric
  plus alert on the outbox backlog.
- **More approval rules**, if the business needs them: thresholds per currency (or conversion to a base currency),
  approver levels, delegation, and withdrawing an IA.
- **Audit and notifications:** a consumer that emails the requester, and "awaiting my decision" notifications for approvers.
- **API:** optimistic concurrency for clients (`ETag`/`If-Match`), searching and sorting the list by more fields, rate limiting.
- **Frontend:** end-to-end tests (Playwright) for the whole flow, nicer confirmation dialogs, i18n.
- **Operations:** a CI pipeline (build, test, image scan), distributed tracing (Micrometer Tracing + OpenTelemetry), and
  making the demo profile impossible to enable in production.

## Observability

- **Health:** `/actuator/health` (public), plus `liveness` and `readiness` probes for Kubernetes. Readiness includes the
  database. docker compose uses it so the UI starts only once the API is ready.
- **Metrics** (`/actuator/prometheus`, requires login): `investment_applications_submitted_total`,
  `investment_applications_decisions_total{decision}`, `investment_applications_finalized_total{status}`,
  `outbox_events_published_total`, `outbox_events_failed_total`, plus the standard JVM, HTTP and DB pool metrics. The
  outbox failure counter is the one to alert on.
- **Structured logs:** in compose the logs are JSON in Elastic Common Schema (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`).
  Business events are logged with fields (`applicationId`, `approver`, `decision`, `status`), so they can be searched
  without parsing the message text. Local runs keep readable plain-text logs.

## Time handling

All timestamps are `Instant` values, stored as `timestamptz` and written in UTC (`hibernate.jdbc.time_zone: UTC`),
so they do not depend on the server's time zone. The web UI shows them in the user's local time.

## AI usage

I used Claude Code (Anthropic) as a pair programmer: to scaffold the project, draft the code, tests and this README, and
to run the build, the tests and a smoke test of the running containers. I reviewed every file and made the design
decisions myself (layered packages, outbox instead of publish-after-commit, row lock, visibility rules, demo users
only in a profile). The test suite caught problems in the generated code, and I fixed them: optimistic locking alone
did not prevent concurrent double approval, a metric name clashed with the reserved OpenMetrics `_created` suffix,
and the `Location` header was wrong behind nginx. I rejected some suggestions to keep the solution small, for example
MapStruct, Lombok, and a full RabbitMQ setup. I also compared this solution with a second, independently
generated implementation and took over its best ideas: API versioning, business codes instead of ids,
configurable ports, UTC timestamps, and a fix for the `/error` page being blocked by Spring Security.
I kept PostgreSQL-only tests instead of its in-memory H2 database, because the locking behaviour under
test is PostgreSQL-specific.
