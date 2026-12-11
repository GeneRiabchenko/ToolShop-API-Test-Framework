# REST Assured API tests — Toolshop

[![API tests](https://github.com/GeneRiabchenko/ToolShop-API-Test-Framework/actions/workflows/api-tests.yml/badge.svg?branch=master)](https://github.com/GeneRiabchenko/ToolShop-API-Test-Framework/actions/workflows/api-tests.yml)
[![Allure report](https://img.shields.io/badge/Allure-report-orange)](https://generiabchenko.github.io/ToolShop-API-Test-Framework/)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=GeneRiabchenko_ToolShop-API-Test-Framework&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=GeneRiabchenko_ToolShop-API-Test-Framework)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=GeneRiabchenko_ToolShop-API-Test-Framework&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=GeneRiabchenko_ToolShop-API-Test-Framework)
[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=GeneRiabchenko_ToolShop-API-Test-Framework&metric=code_smells)](https://sonarcloud.io/summary/new_code?id=GeneRiabchenko_ToolShop-API-Test-Framework)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![REST Assured 6.3](https://img.shields.io/badge/REST%20Assured-6.3-green)
![JUnit 5](https://img.shields.io/badge/JUnit-5-green)

API test automation for the [Practice Software Testing](https://practicesoftwaretesting.com) Toolshop API
([OpenAPI docs](https://api.practicesoftwaretesting.com/api/documentation)).

**[Latest Allure report](https://generiabchenko.github.io/ToolShop-API-Test-Framework/)** — built by CI on every push to master,
with the history of the last 20 runs.

Stack: Java 21, Maven, REST Assured 6.3, JUnit 5, Jackson, Allure 3, Datafaker, WireMock, PDFBox, Awaitility, AssertJ.

## Highlights

- **600+ tests over 16 API areas**, on three levels: main flow, validation and access, stale tokens.
- **Security checks**: IDOR with two real users, role checks, logged-out / refreshed / expired tokens on every
  protected endpoint, lockout after wrong passwords. 9 security findings are pinned by tests (see [Findings](#findings)).
- **Own environment**: the Toolshop API runs in Docker (locally and in CI), so runs are repeatable;
  the public demo server is one flag away (`-Ppublic`).
- **Contract tests**: every response is validated against a JSON schema in `src/test/resources/schemas/`.
- **Mock server**: payment scenarios the real API cannot produce (declined card, outage, slow and broken responses)
  run against WireMock.
- **Quality gate**: every test has an Allure severity; CI fails only when a BLOCKER or CRITICAL test fails.
- **Parallel and clean**: 4 threads, unique test data, tests delete what they create wherever the API allows it.

## Architecture

Tests never build HTTP requests by hand. They call an API client ("Page Object for the API"), which takes a
request spec saying *who* is calling; specs get tokens from a cached, thread-safe provider.

```mermaid
flowchart LR
    T["tests/<br/>JUnit 5 tests per category"] --> B["Base classes<br/>cleanup, test users, waits"]
    T --> C["clients/<br/>one client per resource"]
    T --> D["data/<br/>unique data, boundary values"]
    C --> S["specs/Specs<br/>anonymous / admin / customer / token"]
    S --> P["config/TokenProvider<br/>cached token per role"]
    P --> CF["config/Config<br/>base URL, credentials"]
    C --> M["models/<br/>request and response records"]
    C -->|HTTP + Allure filter| API[("Toolshop API<br/>Docker or public demo")]
    T -.->|JSON schema| SC["resources/schemas/"]
```

| Layer | Role |
|---|---|
| `tests/` | test classes per category; base classes register cleanup and give helpers (`BaseTwoUsersTest` registers an owner and a stranger for IDOR) |
| `clients/` | one method per endpoint, annotated with `@Step`, returns the raw `Response`; clients never assert |
| `specs/` | every request and shared response spec (status, content type, response time < 5 s) |
| `config/`, `auth/` | base URL and credentials, cached tokens per role, temporary users, stale tokens |
| `models/`, `data/` | Jackson records, unique test data, boundary values (`Lengths`) |
| `support/` | catalog of protected endpoints for the auth tests, TOTP codes, SSE parsing |

## Test levels

Every category is covered on three levels of depth:

1. **Main flow** — the entity is created, read, updated and deleted (`*CrudTest`).
2. **Validation and access** — JSON schema of responses, field lengths by boundary value analysis,
   requests without a token, IDOR (one user uses the id of another user's data), role checks
   (`*ValidationTest`, `*AccessTest`, `*IdorTest`, `*AuthTest`).
3. **Stale tokens** — a logged-out token, a token replaced by refresh and a token with `exp` in the past
   are rejected with 401 on every protected endpoint (`*AuthTest`). A real token that expired on its own
   (lifetime 300 s) is checked by `ExpiredTokenTest`, which is slow and off by default.

## Coverage

| Category | Level 1 | Level 2 | Level 3 |
|---|---|---|---|
| Brand | CRUD, list, search | schema, `name`/`slug` 1..120 on POST/PUT/PATCH, 409/422/404, customer delete → 403 | ✅ |
| Category | CRUD, tree, subcategory, search | schema, `name`/`slug` 1..120, parent with children → 409, customer delete → 403 | ✅ |
| Product | CRUD, filters, search, related | schema, `name` 1..120, `description` ..1250, price 0.01..99999999.99, customer delete → 403 | ✅ |
| Product Spec | add, read, update, delete | schema, `spec_name` 1..100, `spec_value` 1..255, `spec_unit` ..30 | ✅ |
| Image | list | schema, unique ids, products use known images | — (public) |
| Cart | create, add, quantity, remove, delete | schema, quantity 1..99 on add and update, invalid product, 404 | — (public) |
| Favorite | add, read, list, delete | schema, duplicate 409, product validation, **IDOR** | ✅ |
| User | register, me, PATCH/PUT own profile, change password, admin delete | schema, 9 fields by spec limits, email 256, password rules, duplicate email, **IDOR** | ✅ |
| Login and session | refresh, logout, login after logout, other sessions survive logout | unknown email, missing fields, lockout after 3 wrong passwords (423), counter reset, admin unlock | ✅ |
| TOTP | setup, enable with a real code | wrong / malformed codes, setup twice, restricted token after login | ✅ |
| Invoice | checkout, list, search, PUT/PATCH, admin status, guest checkout, PDF download and content | schema, `billing_street` 1..70, `status_message` 5..50, enums, address check, **IDOR** | ✅ |
| Payment | 4 methods with dummy details; credit card on a mock server | schema, required details per method, card format; mock: declined card, outage, slow and broken responses | — (public) |
| Contact | guest and customer messages, admin reply and status, attachment | schema, `subject` 1..120, `message` 1..250, `name`, **IDOR** | ✅ |
| Postcode | lookup | schema, stable result, required params, format | — (public) |
| Report | 7 reports for admin | schemas, customer → 403, row counts, `years` parameter | ✅ |
| Stream | SSE open → sale × N → end | sale consistency, seed, `limit` 1..50, interval minimum | — (public) |

## Mock server (WireMock)

`PaymentMockTest` runs against a local WireMock server instead of the demo API. It covers what the real
API cannot give on demand: a credit card payment (with dummy all-zero card data that never leaves the
machine), the exact request our client sends, a declined card (402), an outage (503 with Retry-After),
a slow response, a broken body, a dropped connection, and that a payment is sent only once.

It does not test the real API's behaviour — `PaymentTest` does. Stub responses copy the real format.
Run only the mock tests:

```bash
mvn test -Dgroups=mock
```

## Findings

Tests for findings pin the **current** behaviour, so they pass and keep the finding visible in the report.
When the API is fixed they fail: change the expectation and remove the tag.

```bash
mvn test -Dgroups=security-finding
mvn test -Dgroups=known-issue
```

### Security findings (`security-finding`)

| Finding | Expected | Actual |
|---|---|---|
| `POST/PUT/PATCH` brands, categories, products work without a token | 401 | 200/201 — anyone can change the catalog and prices |
| A customer can add, change and delete product specs | 403 | 201/200/204 |
| A customer's cart can be read, changed and deleted by anyone with its id | 401/403 | 200/204 |
| IDOR: another user reads a favorite by id | 404 | 200 with the owner's `user_id` |
| A customer searches all users via `/users/search` | 403 (like `/users`) | 200 with email, phone, address of every user |
| A duplicate email on profile update returns the raw SQL error | neutral 409/422 | SQL text, database name and host |
| IDOR: another user changes the status of an invoice | 403/404 | 200, status changed |
| IDOR: another user downloads a rendered invoice PDF | 403/404 | 200 with the owner's PDF |
| IDOR: another user replies to a contact message and changes its status | 403/404 | 201/200 |

### Known issues (`known-issue`)

- 500 instead of 422/404: unknown `parent_id` (categories), unknown `brand_id` and price above 99999999.99
  (products), credit card without details (invoices), `name` of exactly 120 characters (contact),
  `years=abc` (reports), malformed user id on delete, `/users/refresh` without a valid token.
- A user with TOTP enabled cannot complete the login (verify → 401, login with `totp` → 500).
- Accepted but should be rejected: negative price, `co2_rating` outside A..E, email without `@`,
  invoice from an empty cart, unknown payment method or empty payment request ("Payment was successful"),
  0 installments, unknown postcode country, cart quantity above 99 by adding twice.
- Inconsistent: deleting another user's favorite answers 204 but deletes nothing; status `ON_HOLD`
  from the spec is rejected for messages; one country appears as "The Netherlands" and "NL" in reports;
  a seed category slug contains a space; invalid stream `limit` is silently replaced with 1;
  a `role` field is rejected by `PUT /users/{id}` (403) but silently ignored by `PATCH`.

### Other API behaviour

- On a duplicate slug, `POST` returns a field error, `PUT` returns `{"message": "Duplicate Entry"}` (both 409).
- An empty field is "required" on `POST` but "must be a string" on most `PUT`/`PATCH`.
- Search splits the query into words, so tests search by a unique suffix.
- Invoices need a billing city that belongs to the country; tests use a seed address (Delfzijl, NL).

## Project structure

```
src/test/java/io/github/generiabchenko/toolshop/
  config/    Config (environment, .env), Role, TokenProvider (cached tokens per role)
  auth/      Tokens (login, logged-out / refreshed / expired tokens), TestUsers (temporary users)
  specs/     Specs — shared Request/ResponseSpecification
  models/    request and response records
  clients/   one client per resource — "Page Object for the API"
  data/      unique test data, Lengths (boundary values)
  support/   Endpoint, ProtectedEndpoints (catalog for auth tests), Totp, SseEvents
  tests/     BaseApiTest (cleanup), BaseTwoUsersTest (owner + stranger for IDOR),
             AuthRequiredTest (levels 2–3), ExpiredTokenTest (slow)
  tests/<category>/   tests per category
src/test/resources/
  schemas/   JSON schemas (API contract)
  junit-platform.properties   parallel execution (4 threads)
docker/
  docker-compose.yml   the Toolshop API in Docker (API, nginx, scheduler, MariaDB, Redis, mail catcher)
  toolshop.sh          up / reset / down / status / logs
config/pmd/ruleset.xml            PMD rules used by the lint
.github/workflows/api-tests.yml   CI: lint, then tests + Allure report on GitHub Pages, and Sonar analysis
```

## Running locally

Requires Java 21, Maven 3.9+ and Docker with Compose v2.

The tests run against the Toolshop API in Docker on `http://localhost:8091` by default, so the database is
yours: no data from other people, no resets in the middle of a run, and a fresh state whenever you want it.

```bash
docker/toolshop.sh up      # first run pulls ~1 GB; starts the API and seeds the database
mvn test                   # with the accounts in .env or environment variables (see Credentials)
```

The whole suite takes about a minute locally. Other commands:

```bash
docker/toolshop.sh reset   # drop everything and seed again (also renders the seed invoice PDFs, ~2 min)
docker/toolshop.sh status  # containers and GET /status
docker/toolshop.sh logs    # API, nginx and scheduler logs
docker/toolshop.sh down    # remove the containers and the database
```

What the stack runs (images of [testsmith-io/practice-software-testing](https://github.com/testsmith-io/practice-software-testing), sprint 5):

- `laravel-api` (PHP-FPM) behind `nginx` on port 8091; `API_PORT=9000 docker/toolshop.sh up` for another port,
  then `BASE_URL=http://localhost:9000`.
- `scheduler` runs `php artisan schedule:work`: every minute it renders invoice PDFs and works the queue.
- `redis` is the cache, as on the public server. With the default file cache every product change calls
  `Cache::flush()`, which also empties the JWT blacklist, and logged-out tokens become valid again.
- `mailcatcher` receives the API's mail; web UI on `http://localhost:1080`.

The upstream `web` and `cron` images are published for arm64 only, so the stack uses stock nginx with the
upstream vhost (`docker/nginx.conf`) and runs the scheduler from the API image.

### Another environment

The base URL comes from `-DbaseUrl`, then `BASE_URL` (environment variable or `.env`), then `http://localhost:8091`.
The public demo API:

```bash
mvn test -Ppublic
```

The public demo server is shared and resets its data now and then, and has short outages (500 errors,
timeouts). A failed test is retried once and, if it then passes, is reported as flaky. While debugging a new
test, turn retries off with `-Dsurefire.rerunFailingTestsCount=0`.

The slow expired-token test waits about 5 minutes and is off by default. Run it:

```bash
mvn test -Dgroups=slow -Dexcluded.groups=none
```

### Credentials

Admin and customer credentials are needed for admin tests, role checks and cleanup. Without them those
tests are skipped. Nothing with credentials is kept in the repository. Locally, either export the variables
or put them in a `.env` file in the project root (ignored by git):

```bash
# .env
BASE_URL=http://localhost:8091
ADMIN_EMAIL=...
ADMIN_PASSWORD=...
CUSTOMER_EMAIL=...
CUSTOMER_PASSWORD=...
```

Use the accounts the Docker seed creates. Environment variables with the same names take priority over `.env`. The same accounts exist on the public demo server; they are listed on the
Practice Software Testing site. Users for IDOR checks are registered by the tests and deleted afterwards.

### Test data left on the server

Tests delete what they create, with these exceptions, because the API does not allow deleting them:
invoices (and the users who own them), and users who replied to a contact message.

Allure report:

```bash
mvn allure:serve
```

## Lint

```bash
mvn -Plint test-compile
```

Two checks, without running the tests:

- **javac with every check** (`-Xlint:all`): raw types, unchecked casts, deprecated APIs and so on.
  On a normal build these warnings are only shown; in the `lint` profile any warning fails the build.
- **PMD** with the rules in [`config/pmd/ruleset.xml`](config/pmd/ruleset.xml): unused imports, fields,
  variables and parameters, redundant fully qualified names, missing braces, empty `catch` blocks and
  other common mistakes. Pure style preferences are left out on purpose.

PMD flags a fully qualified name only when the class is already imported; IntelliJ also flags the rest,
so it is worth running Code → Inspect Code from time to time. In CI the lint runs first, and the tests
start only if it passes.

## Code quality (SonarQube Cloud)

**[Dashboard](https://sonarcloud.io/summary/new_code?id=GeneRiabchenko_ToolShop-API-Test-Framework)** — the
`sonar` CI job analyses the code on every push to master and on every pull request, next to the tests.

All the code of this project is test code, so Sonar is set up (`sonar.*` properties in [`pom.xml`](pom.xml))
to treat `src/test` as main code: every Java rule applies, not only the few test rules. Coverage is not
measured, because a test framework has no production code to cover. The job needs the `SONAR_TOKEN`
secret, and Automatic Analysis must be off in the SonarQube Cloud project (Administration → Analysis Method).

## CI (GitHub Actions)

All settings come from the repository (Settings → Secrets and variables → Actions); there is no `.env` in CI.
The workflow runs the [lint](#lint) first; the tests and the [Sonar analysis](#code-quality-sonarqube-cloud) start only if it passes. By default the workflow starts the Toolshop API in Docker on the runner (`docker/toolshop.sh up`) and runs
the tests against it. To run against another server instead, set the `BASE_URL` variable, or give `baseUrl`
when starting the workflow by hand (Actions → API tests → Run workflow, e.g. `https://api.practicesoftwaretesting.com`).
The job stops early if a secret is missing, so admin tests are never silently skipped.

| Type     | Name                | Description                                               |
|----------|---------------------|-----------------------------------------------------------|
| Variable | `BASE_URL`          | API base URL (optional; empty = Docker API on the runner) |
| Secret   | `ADMIN_EMAIL`       | admin account email (for Docker: the seeded admin)        |
| Secret   | `ADMIN_PASSWORD`    | admin account password                                    |
| Secret   | `CUSTOMER_EMAIL`    | customer account email (for Docker: the seeded customer)  |
| Secret   | `CUSTOMER_PASSWORD` | customer account password                                 |
| Secret   | `SONAR_TOKEN`       | SonarQube Cloud token for the `sonar` job                 |

### Quality gate

Every test has an Allure `@Severity` (rules in [CLAUDE.md](CLAUDE.md#severity-and-the-quality-gate)).
The tests step itself never fails the job; after the report is built, the **Quality gate** step runs
`allure quality-gate` with [`allurerc.mjs`](allurerc.mjs):

- a failed or broken **BLOCKER** or **CRITICAL** test fails the job;
- NORMAL, MINOR and TRIVIAL failures are visible in the report (and in the tests step log) but do not block;
- a run without any results (compile error, crash) fails too;
- a test that failed and then passed on Surefire's retry counts as passed.

The same check locally:

```bash
mvn test -Dmaven.test.failure.ignore=true
mvn allure:report
.allure/bin/allure quality-gate target/allure-results --config allurerc.mjs
```

### Report history

The report keeps the last 20 runs (`historyLimit` in [`allurerc.mjs`](allurerc.mjs)) for trends, test history and
"new failed / fixed" marks. Locally they are in `.allure/history/report/history.jsonl` (ignored by git).
In CI the runner starts empty, so the workflow downloads `history.jsonl` from the published report on GitHub Pages
before building the report and publishes the updated file with it. PR runs are compared with master's history
but do not publish theirs.

To publish the report: Settings → Pages → Source: **GitHub Actions**.
The report is also available as the `allure-report` artifact of every run.
