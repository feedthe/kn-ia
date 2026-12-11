# Investment Application Approval Service

A backend service and web UI for creating **Investment Applications (IAs)** and approving or rejecting them.
The number of approvals an IA needs depends on its amount: `required approvers = ceil(amount / 1000)`.

|Part|Stack|
|-|-|
|Backend|Java 25, Spring Boot 4.1, Spring Security, Spring Data JPA, Flyway, PostgreSQL 17, springdoc|
|Frontend|React 19, TypeScript, Vite, React Router, TanStack Query|
|Delivery|Docker (multi-stage, non-root images), docker compose|
|Tests|JUnit 5, Testcontainers (real PostgreSQL), MockMvc, Vitest, Testing Library|

\---

## Quick start

Requires only Docker.

```bash
docker compose up --build
```

If a port is already taken, change the host ports: `FRONTEND\_PORT=3001 BACKEND\_PORT=18080 DB\_PORT=15432 docker compose up --build`.

|What|URL|
|-|-|
|Web UI|http://localhost:3000|
|Swagger UI (demo profile)|http://localhost:8080/swagger-ui.html|
|OpenAPI JSON|http://localhost:8080/v3/api-docs|
|Health (public)|http://localhost:8080/actuator/health|
|Prometheus metrics (`olivia`)|http://localhost:8080/actuator/prometheus|

**Demo users.** The password for every user is `password`. They exist only when the `demo` Spring profile is active, which compose turns on.

|User|Roles|Good for trying|
|-|-|-|
|`alice`|REQUESTER|Creating IAs, seeing only your own|
|`bob`|REQUESTER|Checking that you cannot see alice's IAs|
|`carol`|APPROVER|Approving or rejecting|
|`dave`|APPROVER||
|`erin`|APPROVER|(3 approvers, so an IA up to 3,000 can be fully approved)|
|`frank`|REQUESTER + APPROVER|Segregation of duties: cannot approve own IA|
|`olivia`|OPS|Reading metrics. No other user may|

A quick tour: log in as `alice` and create an IA of 1,500 (it needs 2 approvals). Then log in as `carol` and approve it (still pending, 1/2). Then log in as `dave` and approve it: it becomes approved, and `docker compose logs backend` shows the `investment-application.approved` event.

### Try the API with curl

```bash
curl -u alice:password -H 'Content-Type: application/json' \\
  -d '{"title":"Laptops","description":"Refresh","amount":1500,"currency":"EUR","categoryCode":"IT","costCenterCode":"IT-100"}' \\
  http://localhost:8080/api/v1/applications

curl -u carol:password -H 'Content-Type: application/json' \\
  -d '{"decision":"APPROVE","comment":"Within budget"}' \\
  http://localhost:8080/api/v1/applications/1/decisions

curl -u carol:password 'http://localhost:8080/api/v1/applications?status=PENDING\&page=0\&size=20'
```

\---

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
cd backend \&\& ./mvnw verify     # Docker must be running (Testcontainers starts PostgreSQL).
cd frontend \&\& npm test         # Vitest + Testing Library
cd frontend \&\& npm run build    # type-check + production build
```

The same commands run on every push in GitHub Actions (`.github/workflows/ci.yml`).

What the tests cover:

|Test|Level|What it proves|
|-|-|-|
|`ApprovalPolicyTest`|unit|The `ceil(amount/1000)` rule at its edges: 1000 → 1, 1000.01 → 2, 0.01 → 1, and the largest accepted amount. Zero and negative amounts are refused.|
|`InvestmentApplicationTest`|unit|The state machine: pending until the last approval, one rejection is final, no deciding on your own IA, no deciding twice, no decisions after a final status.|
|`InvestmentApplicationApiTest`|integration (HTTP + PostgreSQL)|Authentication (401, no browser login pop-up), role rules (403, including metrics for operators only), validation errors per field, an amount above the maximum is a `400` and not a `500`, cost center must match category, visibility (requesters see only their own IAs, 404 for others), filtering and paging, the full approve and reject flows, exactly one outbox event per final status, and the event surviving a broker outage.|
|`ConcurrentDecisionTest`|integration|Three approvers approve an IA that needs 2 approvals at the same moment. Exactly 2 succeed, 1 gets a conflict, and exactly 1 event is created. *If you remove the row lock, this test fails: all 3 decisions are stored.*|
|`SecurityPropertiesTest`|unit|The user configuration is checked at startup: a mistyped role, a user without roles or without a name is refused.|
|`ErrorHandlingTest`|integration (real HTTP server)|An unexpected exception reaches the client as `500` with no exception details, not as `403`. MockMvc skips the servlet's error forward, so this test calls a real server on a random port.|
|`ApplicationForm.test.tsx`|component|Cost centers are filtered by category and reset when the category changes, the approvals preview, client-side validation, the submitted payload, and server field errors.|

\---

## Design decisions and trade-offs

**Authentication: HTTP Basic with in-memory users, stateless.** The task allows a simple approach, and Basic is the
simplest one that is still real: credentials are checked by Spring Security against BCrypt hashes, with no session and
no cookie. Users come from configuration (`app.security.users`), and **there are no users by default**. The demo users exist only in the `demo`
profile, so a misconfigured deployment cannot be entered with well-known passwords. *Rejected:* JWT with a hand-made
token endpoint. That is more code, with no benefit in this scope. In production
I would use OIDC (e.g. AWS Cognito, Keycloak or Entra ID) with `spring-boot-starter-oauth2-resource-server`. Because the rest of the
code only reads roles from Spring Security's `Authentication` (`CurrentUser.from`), only `SecurityConfig` would change.

**Authorization in three layers.** URL rules decide who must log in. `@PreAuthorize` decides which role may call which
operation. Ownership rules depend on data, so they live in the service and the domain.

**Notification event: transactional outbox with a pluggable publisher.** When an IA becomes final, an `outbox\_event`
row is written **in the same transaction** as the status change. A scheduled relay then sends it to an `EventPublisher`.
The implementation included here (`LoggingEventPublisher`) writes the event as a structured log entry.

* *Why not just publish after commit?* If the broker is down, or the process dies between the commit and the publish, the
event is lost. If you publish before the commit, you can announce a decision that is then rolled back. The outbox
avoids both problems and is tested: `eventStaysInOutboxWhileBrokerIsDownAndIsDeliveredLater`.
* Delivery is **at-least-once**, and each event has a stable `eventId` that consumers use to deduplicate.
`FOR UPDATE SKIP LOCKED` lets several service instances run the relay safely.

**Concurrency: a pessimistic row lock per IA.** Two approvers approving at the same moment must not both finalize the
IA, or emit two events. `findByIdForUpdate` (`SELECT ... FOR UPDATE`) makes decisions on the same IA run one after the
other. Decisions on *different* IAs don't block each other. I first expected `@Version` (optimistic locking) to be
enough. `ConcurrentDecisionTest` showed it is not: adding a `Decision` row does not change the parent's version, so 3 of
3 concurrent approvals were stored. The lock fixed it. I then removed `@Version` (migration `V4`): deciding is the only
operation that updates an IA, and it always takes the lock, so the version column protected nothing. A unique
constraint `(application\_id, approver)` is the last line of defense.

**Rules in the domain model.** `InvestmentApplication` is a small state machine (`PENDING → APPROVED | REJECTED`). The
service handles transactions and side effects, and the entity decides. *Rejected:* rules spread across the service, which
is harder to test and easier to bypass.

**Required approvals are stored when the IA is created**, not computed on every read. The amount cannot change, so the
value is stable. It also keeps working if the rule changes later (existing IAs keep the rule they were created under).

**The category is not stored on the IA.** The cost center implies it, so storing both would allow inconsistent data.
The request still sends `categoryCode`, and the server checks that the cost center belongs to it.

**Schema owned by Flyway, `ddl-auto=validate`.** Hibernate never changes the schema. It only checks that the mapping
matches. The database also has check constraints (positive amount, valid status, `finalized\_at` set exactly when the IA is final).

**PostgreSQL in tests (Testcontainers).** The behaviour that matters here (row locks, `SKIP LOCKED`, Flyway
SQL) is specific to PostgreSQL. With H2, the concurrency test would prove nothing.



**Unexpected errors stay visible.** The servlet container forwards a failed request to Spring
Boot's `/error` page, and Spring Security checks that forward too. If `/error` is not permitted, a
real bug reaches the client as 403 and is hard to diagnose. `/error` is permitted (it never shows stack
traces or exception messages), and `ErrorHandlingTest` checks this against a real server.



**Frontend: React instead of the preferred Angular.** I have more experience with React, and feel mor comfortable with it. The UI is small and talks to the
backend only through the REST API, so the same screens could be rebuilt in Angular without touching the backend.



**Frontend: React Query for server state, no global state library.** All data comes from the server. React Query
handles caching, loading and error states, and refreshes lists after changes. The form is a component without data
fetching of its own, so it can be tested without network mocks. nginx serves the app and proxies `/api`, so the browser
sees a single origin (no CORS).



**Metrics and business logs are written after the commit.** The counters and the "created" / "decision recorded"
log lines are registered as an after-commit callback, so a transaction that rolls back is never counted or logged.



**Safe defaults.** No users, no API docs and no metrics access exist unless configuration adds them. The `demo`
profile turns on the demo users and Swagger UI. The user configuration is validated at startup, so a mistyped role
stops the application instead of creating a user who can do nothing.



**Kept simple on purpose:** hand-written DTO mapping (no MapStruct), no Lombok (records cover most cases), no
separate API module, no generic "base entity".

\---

## Assumptions

1. **Amount thresholds apply in the IA's own currency.** There is no currency conversion, so 1,500 USD and 1,500 EUR
both need 2 approvals. Currencies are limited to a configured list (`EUR, USD, GBP, CHF, SEK`).
2. **Amount:** greater than 0, at most 2 decimals, at most 12 integer digits (so the approver count always fits an
`int`; larger amounts get a `400`). Exactly 1,000.00 needs 1 approval, 1,000.01 needs 2.
3. **The requester cannot approve or reject their own IA**, even if they also have the approver role.
4. **Each approver decides once per IA**, and a decision cannot be changed or withdrawn.
5. **Any approver may approve any IA.** There is no routing to specific approvers, departments or approval levels.
6. **A rejection is final** (one rejection rejects the IA, as the task says), even if some approvals were already given.
Decisions after a final status are refused with `409 Conflict`.
7. **Approvers see all IAs. Requesters see only their own.** A user with both roles sees all of them.
8. **An IA can need more approvals than there are approvers.** The demo has 3 approvers, so an IA above 3,000 cannot
be fully approved in the demo. A real system would warn about this with more users or special approving rules/limits.

## Known limitations

* **Real identity provider** (OIDC/JWT) instead of in-memory users. With Basic auth, the UI keeps the credentials in
`sessionStorage` for the length of the tab session. That is acceptable for a demo, but a short-lived token is better.
* **A message broker:** a RabbitMQ or Kafka `EventPublisher`, published outbox rows cleaned up after N days, and a metric
plus alert on the outbox backlog.
* **Outbox limits:** event order is kept by one relay instance only (with several instances, `SKIP LOCKED` lets a newer
event overtake an older one), and an event that can never be published blocks the ones behind it. Next steps: an
attempt counter with a dead-letter state, and a partition key if consumers need strict order.
* **Frontend:** end-to-end tests (Playwright) for the whole flow, nicer confirmation dialogs, i18n.

## Observability

* **Health:** `/actuator/health` (public), plus `liveness` and `readiness` probes for Kubernetes. Readiness includes the
database. docker compose uses it so the UI starts only once the API is ready.
* **Metrics** (`/actuator/prometheus`, requires the `OPS` role; demo user `olivia`): `investment\_applications\_submitted\_total`,
`investment\_applications\_decisions\_total{decision}`, `investment\_applications\_finalized\_total{status}`,
`outbox\_events\_published\_total`, `outbox\_events\_failed\_total`, plus the standard JVM, HTTP and DB pool metrics. The
business counters are incremented after the commit. The outbox failure counter is the one to alert on.
* **Structured logs:** in compose the logs are JSON in Elastic Common Schema (`LOGGING\_STRUCTURED\_FORMAT\_CONSOLE=ecs`).
Business events are logged with fields (`applicationId`, `approver`, `decision`, `status`), so they can be searched
without parsing the message text. Local runs keep readable plain-text logs.

## AI usage

I used Claude Code (Anthropic) as a pair programmer: to scaffold the project, draft and iterate the code, tests and partially this README, and
to run the build, the tests and a smoke test of the running containers. I reviewed every source file and made the design
decisions myself (layered packages, outbox instead of a broker, row lock, visibility rules, demo users,  API versioning). The test suite caught problems in the generated code, and I fixed them.
I rejected some suggestions to keep the solution small, for example a full RabbitMQ/Kafka setup. I kept PostgreSQL-only tests instead of its in-memory H2 database, because the locking behaviour under test is PostgreSQL-specific.

