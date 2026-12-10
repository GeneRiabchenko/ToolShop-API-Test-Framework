# REST Assured API tests — Toolshop

API test automation for the [Practice Software Testing](https://practicesoftwaretesting.com) Toolshop API
([OpenAPI docs](https://api.practicesoftwaretesting.com/api/documentation)).

Stack: Java 21, REST Assured 6.3, JUnit 5, Jackson, Allure, Datafaker.

## Test pyramid

Every category is covered on three levels:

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
src/test/java/com/example/api/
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
.github/workflows/api-tests.yml   CI + Allure report on GitHub Pages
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

## CI (GitHub Actions)

All settings come from the repository (Settings → Secrets and variables → Actions); there is no `.env` in CI.
By default the workflow starts the Toolshop API in Docker on the runner (`docker/toolshop.sh up`) and runs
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
