# TANROADS Revenue Billing System

A Spring Boot + PostgreSQL billing system for TANROADS revenue: road reserve use, axle load control, materials testing, material extraction, damage recovery and other fees.

Every bill line belongs to a **sub-source** under a **revenue source**. The sub-source carries the billing unit, GFS code, GePG code, fund and versioned tariffs. Bills are priced by the server from the tariff in force on the bill date, get a GePG control number, and are settled by GePG payment notifications.

> **Status: working prototype.** Rates, GFS codes and legal references in `V2__catalogue.sql` are placeholders. The GePG integration is a mock. Confirm everything with TANROADS Finance before go-live.

## Features

- **Catalogue:** 6 revenue sources and 26 sub-sources (RR, AL, MT, MX, DR, OT), each with versioned tariffs and rate classes.
- **Maker-checker:** revenue officers (MAKER) propose sub-sources and tariff versions. Finance (CHECKER) approves them, and nobody can approve their own entry. Approving a new tariff closes the previous version the day before it starts, so old bills keep their rate.
- **Billing:** bills are priced only by the server; officers cannot type an amount. Each bill gets a bill number and a GePG control number. The due date follows the longest due period on the bill's lines.
- **Payments:** a GePG callback endpoint records payments and ignores repeats of the same receipt number. Partial payments are supported, and payments can be marked as reconciled with the bank.
- **Arrears:** you can send reminders and apply the AL-03 late penalty to overdue overload bills (once per bill). Bill cancellation needs the checker role.
- **Reports:** a dashboard for the financial year (July to June), and revenue by source and sub-source with arrears grouped by age and Roads Fund collections.
- **Central billing hub:** external systems such as the weighbridge send charges through an API instead of calling GePG themselves. The hub prices each charge, issues the bill and control number, and sends a signed notification back when the bill is paid, updated or cancelled. Resending the same ticket returns the same bill.
- **Audit:** every change is written to `audit_log`.

## Run it

### Option A: Docker (simplest)

```bash
docker compose up --build
```

Open http://localhost:8081 and sign in. (Port 8080 is often taken by other software, such as the EDB PostgreSQL web server, so Docker uses 8081.)

| User | Password | Role |
| --- | --- | --- |
| `maker` | `maker123` | Revenue officer: creates bills, sub-sources, tariffs, customers |
| `maker2` | `maker123` | Second revenue officer |
| `checker` | `checker123` | Finance: approves, cancels, reconciles |

### Option B: local Java

Requirements: JDK 21, Maven 3.9+, PostgreSQL 16.

```bash
createuser -P tanroads            # password: tanroads
createdb -O tanroads tanroads_billing
mvn spring-boot:run
```

Flyway creates the schema and catalogue on first start. With `DEMO_DATA=true` (the default), fictional customers, bills and payments are loaded into an empty database.

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/tanroads_billing` | Database |
| `DB_USER` / `DB_PASSWORD` | `tanroads` / `tanroads` | Database login |
| `DEMO_DATA` | `true` | Load fictional data into an empty database |
| `MAKER_PASSWORD` / `CHECKER_PASSWORD` | `maker123` / `checker123` | Prototype user passwords |
| `GEPG_CALLBACK_TOKEN` | `change-me-in-production` | Shared token for the GePG callback (prototype only) |
| `GEPG_SIMULATION` | `true` | Allow the "simulate payment" button. Set `false` in production |
| `PORT` | `8080` | HTTP port |
| `ALLOW_HTTP_CALLBACKS` | `false` | Allow plain-http callback URLs for source systems (local testing only) |

## Weighbridge and other source systems

The weighbridge (and later other systems) bills through this hub. It does not call GePG itself.

1. Finance (checker) registers the system on **Connected systems**, choosing its allowed sub-sources (AL-01, AL-02 for the weighbridge) and its https callback URL. The page shows the API key and webhook secret once.
2. The weighbridge sends each charge with its ticket number as `externalRef`:

```bash
curl -X POST http://localhost:8080/api/integration/v1/charges \
  -H 'X-Api-Key: demo-weighbridge-key-change-me' -H 'Content-Type: application/json' \
  -d '{"externalRef":"VGZ-2026-200001",
       "payer":{"tin":"109-445-871","name":"Mzizima Haulage Co.","phone":"+255 754 000 103"},
       "itemRef":"Weighbridge ticket VGZ-2026-200001",
       "lines":[{"subSourceCode":"AL-01","rateClass":"Axle overload","quantity":2600,"description":"T 777 DXC"}]}'
```

   The reply (`201`) carries `billNo`, `controlNumber`, `total`, `dueDate` and `status`. Sending the same `externalRef` again returns `200` with the same bill and `"duplicate": true`.
3. `GET /api/integration/v1/charges/{externalRef}` returns the current status and payments.
4. When the bill is paid, updated (late penalty) or cancelled, the hub POSTs a JSON event to the callback URL with the header `X-Signature: sha256=<hex HMAC-SHA256 of the raw body, keyed with the webhook secret>`. Reply with any 2xx. Failed deliveries are retried with backoff (1, 2, 4 … 60 minutes, 20 attempts) and can be retried by hand from the Connected systems page.

During migration, a station may send its own calculated fee using rate class `Station-assessed fee (TZS)` with the amount as the quantity.

With `DEMO_DATA=true`, a demo system `WBMS` is registered with API key `demo-weighbridge-key-change-me` and no callback URL. Never use it outside a test environment.

## Tests

```bash
mvn test
```

The tests start PostgreSQL with Testcontainers, so Docker must be running. They cover pricing from tariffs, idempotent GePG payments, blocked sub-sources, maker-checker approval, tariff version closing, the late penalty, role checks on the API, the callback token, and the weighbridge integration (duplicate tickets, allowed sub-sources, API keys, payment notifications and retries).

## REST API

All endpoints need a signed-in session except the GePG callback. State-changing calls need the `X-XSRF-TOKEN` header, which comes from the `XSRF-TOKEN` cookie.

| Method | Path | Role | Purpose |
| --- | --- | --- | --- |
| GET | `/api/me` | any | Current user and roles |
| GET | `/api/sources` | any | Full catalogue with sub-sources, tariffs and rates |
| POST | `/api/sources/{code}/sub-sources` | MAKER | Propose a sub-source (pending approval) |
| POST | `/api/sub-sources/{code}/approve` | CHECKER | Approve a sub-source and its first tariff |
| POST | `/api/sub-sources/{code}/status` | CHECKER | Suspend, reactivate or retire a sub-source |
| POST | `/api/sub-sources/{code}/tariffs` | MAKER | Propose a new tariff version |
| POST | `/api/sub-sources/{code}/tariffs/{v}/approve` | CHECKER | Approve a tariff version |
| GET/POST | `/api/customers` | any / MAKER | List or add customers |
| GET | `/api/bills?status=OVERDUE` | any | List bills, optionally by status |
| GET | `/api/bills/{billNo}` | any | Bill with lines and payments |
| POST | `/api/bills` | MAKER | Issue a bill (server prices it) |
| POST | `/api/bills/{billNo}/reminders` | any | Log a reminder |
| POST | `/api/bills/{billNo}/late-penalty` | MAKER | Add the AL-03 penalty to an overdue overload bill |
| POST | `/api/bills/{billNo}/cancel` | CHECKER | Cancel an unpaid bill with a reason |
| POST | `/api/bills/{billNo}/simulate-payment` | any | Development only: fake a GePG payment |
| GET | `/api/payments` | any | Payments |
| POST | `/api/payments/reconcile` | CHECKER | Mark unmatched payments as reconciled |
| POST | `/api/gepg/callback` | token | GePG payment notification |
| GET | `/api/source-systems` | any | Connected systems with pending and failed notifications |
| POST | `/api/source-systems` | CHECKER | Register a system; returns its API key and webhook secret once |
| POST | `/api/source-systems/{code}/active` | CHECKER | Enable or disable a system |
| GET | `/api/source-systems/events` | any | Recent notifications to systems |
| POST | `/api/source-systems/events/{id}/retry` | CHECKER | Retry a failed notification |
| POST | `/api/integration/v1/charges` | API key | Source system sends a charge |
| GET | `/api/integration/v1/charges/{externalRef}` | API key | Source system checks a charge |
| GET | `/api/dashboard` | any | Financial year to date figures |
| GET | `/api/reports/revenue` | any | Revenue by source and sub-source, arrears ageing |

Example GePG notification (prototype format):

```bash
curl -X POST http://localhost:8080/api/gepg/callback \
  -H 'Content-Type: application/json' -H 'X-GePG-Token: change-me-in-production' \
  -d '{"controlNumber":"991200000003","amount":850000,"receiptNo":"GPG123456","channel":"Bank","paidOn":"2026-12-07"}'
```

## Project layout

```
src/main/java/tz/go/tanroads/billing
  domain/    JPA entities: RevenueSource, SubSource, TariffVersion, RateLine, Customer, Bill, BillLine, Payment, AuditLog
  repo/      Spring Data repositories
  service/   CatalogueService, BillingService, PaymentService, ReportService, CustomerService
  gepg/      GepgClient port and MockGepgClient
  integration/  Source systems, charge API, notification outbox and webhook sender
  web/       REST controllers and error handling
  api/       Request and response records
  config/    Security (form login, roles, CSRF) and demo data
src/main/resources
  db/migration/  V1 schema, V2 catalogue (placeholder rates), V3 source systems and notifications
  static/        Browser client (HTML, CSS, JavaScript)
```

## Before production

- [ ] Replace placeholder rates, GFS codes and GN references with figures from TANROADS Finance, as new tariff versions.
- [ ] Implement a real `GepgClient`: signed XML bill submission, asynchronous control numbers, and signature checks on callbacks.
- [ ] Replace in-memory users with TANROADS' directory (LDAP or SSO). Add regional scoping of data.
- [ ] Bank statement import for reconciliation, and an SMS gateway for reminders.
- [ ] Set `GEPG_SIMULATION=false` and strong secrets. Serve over HTTPS.
- [ ] Switch the weighbridge stations to the integration API (see the migration plan) and connect the laboratory system the same way.
- [ ] Daily GePG reconciliation request (`gepgSpReconcReq`) compared against hub payments.
- [ ] Encrypt webhook secrets at rest; route agency-to-agency calls through GovESB if e-GA requires it.
