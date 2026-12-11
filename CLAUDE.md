# CLAUDE.md

REST Assured API tests for the Toolshop API. Default target: the API in Docker on http://localhost:8091
(`docker/`, images of testsmith-io/practice-software-testing); the public demo https://api.practicesoftwaretesting.com
with `-Ppublic`.
Java 21, Maven, REST Assured 6.3, JUnit 5 (parallel, 4 threads), Jackson, Allure 3, Datafaker, WireMock, PDFBox, Awaitility, AssertJ.
All code is test code under `src/test/java/io/github/generiabchenko/toolshop`. README.md has coverage, findings and CI setup.

## Commands

```bash
docker/toolshop.sh up                       # start the local API and seed it (reset: fresh data, down: remove)
mvn test                                    # everything except @Tag("slow")
mvn test -Dtest='LoginTest,SessionTest'     # selected classes
mvn test -Dgroups=security-finding          # or known-issue, mock, slow (-Dexcluded.groups=none for slow)
mvn test -Ppublic                           # public demo API (or -DbaseUrl=... / BASE_URL)
mvn allure:serve                            # report
mvn -Plint test-compile                     # lint: javac -Xlint:all (warnings fail) + PMD, no tests
mvn test -Dmaven.test.failure.ignore=true && mvn allure:report \
  && .allure/bin/allure quality-gate target/allure-results --config allurerc.mjs   # quality gate, as in CI
```

Surefire retries a failed test once (`surefire.rerunFailingTestsCount=1`): the shared demo server has short outages.
Add `-Dsurefire.rerunFailingTestsCount=0` while debugging a new test.

Code must pass the lint (`mvn -Plint test-compile`, rules in `config/pmd/ruleset.xml`); CI runs it before the tests.
No javac warnings: use typed `TypeRef` / `TypeReference` instead of raw `Map.class`, no deprecated APIs.

## Layers

| Package | Role |
|---|---|
| `config/` | `Config` (base URL: `-DbaseUrl`, `BASE_URL`, else localhost:8091; credentials from env vars or a local, git-ignored `.env`; no `.env.example`, CI uses repository secrets), `Role` (ADMIN, CUSTOMER), `TokenProvider` (cached token per role) |
| `auth/` | `TestUser` (temporary user record), `TestUsers` (register / admin delete), `Tokens` (fresh, logged-out, refreshed, expired tokens) |
| `specs/` | `Specs`: every request and shared response spec comes from here |
| `clients/` | one client per resource, the "Page Object for the API" |
| `models/` | request and response records (Jackson) |
| `data/` | unique test data and boundary values (`Lengths`) |
| `support/` | `Endpoint`, `ProtectedEndpoints` (catalog for auth tests), `Totp`, `SseEvents` |
| `tests/` | base classes; `tests/<category>/` holds the tests |
| `src/test/resources/schemas/` | JSON schemas: the API contract |

## How tests authenticate

Never build a token header by hand; always get a `RequestSpecification` from `Specs`:

- `Specs.anonymous()` – no token (public endpoints, login, register, and "no token → 401" checks).
- `Specs.admin()` / `Specs.customer()` – the shared demo accounts. `TokenProvider` logs in once per role and
  reuses the token until 30 s before it expires (thread-safe). Credentials come from `ADMIN_EMAIL`,
  `ADMIN_PASSWORD`, `CUSTOMER_EMAIL`, `CUSTOMER_PASSWORD` (env vars win over `.env`). A test that needs them
  starts with `assumeCredentials(ADMIN)` so it is skipped, not failed, when they are absent.
- `Specs.withToken(token)` – a specific token: a temporary user's (`TestUser.login()`, never cached, so a test may
  log it out or refresh it safely) or a stale one from `Tokens` (`loggedOut`, `replacedByRefresh`, `withExpiryInThePast`).
- `BaseTwoUsersTest.as(user)` – token of the class's `owner` or `stranger`, cached per user and renewed before expiry.

Rules:
- Never invalidate, refresh or send wrong passwords for the shared admin/customer accounts in a way that affects
  other tests. Tests that change an account (logout, refresh, lockout, TOTP, password) register their own user.
- `Tokens` and `TestUsers` use a plain spec without the Allure filter: setup is not the subject of the test.
  A test that is *about* login/logout/refresh calls them through `UsersClient` so they show up in the report.

## How tests use the API clients

- A client wraps one resource: constructor takes a `RequestSpecification`, each method is one HTTP call, is annotated
  with `@Step("...")` and returns the raw `Response`. Clients never assert; tests do.
- The spec decides who is calling: `new InvoicesClient(as(owner))`, `new BrandsClient(Specs.admin())`.
  Base classes expose shortcuts such as `invoicesOf(user)`, `favoritesOf(user)`, and a field like
  `users = new UsersClient(Specs.anonymous())`.
- Assertions: `.then().spec(Specs.ok())` / `Specs.created()` (status, JSON content type, < 5 s), then
  `.body(matchesJsonSchemaInClasspath("schemas/<name>.json"))` for the contract and Hamcrest `body(...)` matchers for values.
  Use `statusCode(...)` for non-JSON or error responses. Deserialize with `.extract().as(Model.class)` when the values are reused.
- Several checks on one object (fields of a fetched record, lines of a PDF) go into one soft assertion, so the report
  lists every mismatch, not just the first: `assertSoftly(softly -> { softly.assertThat(x).as("field").isEqualTo(y); ... })`
  (AssertJ). Name each check with `.as(...)`; compare `BigDecimal` with `isEqualByComparingTo`. Do not use JUnit `assertAll`.
- A new endpoint gets a client method first; a new response shape gets a schema in `resources/schemas/`.
  Endpoints that need a token are also added to `ProtectedEndpoints`, so the category's `*AuthTest`
  (subclass of `AuthRequiredTest`) checks no token, malformed, logged-out, refreshed and expired tokens.

## How tests clean up data

- `BaseApiTest.onCleanup(Runnable)` registers an action that runs after the test (`@AfterEach`) in reverse order,
  even if the test failed; a failing cleanup only logs. Actions are kept per thread, so call `onCleanup`
  from a test or `@BeforeEach`, never from `@BeforeAll`.
- Category base classes register cleanup in their create helpers (`BaseBrandsTest`, `BaseProductsTest`,
  `BaseCartsTest`, `BaseUsersTest.register` …), so a test that creates through the helper needs nothing more.
- Users: `TestUsers.delete(user)` with the admin token. Without admin credentials users stay on the server.
- `BaseTwoUsersTest` registers `owner` and `stranger` in `@BeforeAll` and deletes them in `@AfterAll` (`PER_CLASS`).
- What cannot be deleted through the API: invoices (and the users who own them) and users who replied to a contact
  message. Invoice tests therefore create as few invoices as they can, often one per class in `@BeforeAll`.
- Test data must be unique (`data/*Data`, `TestUsers.uniqueEmail()`), because tests run in parallel and repeatedly
  against a shared server.

## Writing a test

- Place it in `tests/<category>/` and extend the category base (`BaseUsersTest`, `BaseInvoicesTest`, …) or
  `BaseApiTest` / `BaseTwoUsersTest`. The base class carries `@Feature`; the test class carries `@Story`.
- Levels (see README): Level 1 main flow (`*CrudTest`), level 2 validation and access (`*ValidationTest`,
  `*AccessTest`, `*IdorTest`), level 3 stale tokens (`*AuthTest`). Mark sections with `// ---- Level N ----`
  when a class mixes levels.
- Every test has `@DisplayName` in plain English and `@Severity` (see below); long ones get `@Description`.
- Findings pin the current (wrong) behaviour so the suite stays green: `@Tag("security-finding")` or
  `@Tag("known-issue")`, display name prefixed with `[SECURITY FINDING]` / `[KNOWN ISSUE]`, and `@Description`
  with expected vs actual. Add the finding to the README tables.
- Asynchronous server work is awaited with Awaitility (`await().atMost(..).pollInterval(..).until(..)`) in a `@Step`
  helper of the base class (e.g. `BaseInvoicesTest.waitForPdf`); never `Thread.sleep` in a loop. Tests that wait
  minutes for a token to expire are `@Tag("slow")`.
- Payment scenarios the real API cannot produce go to WireMock (`PaymentMockTest`, `@Tag("mock")`).

## Severity and the quality gate

Every test method carries `@Severity(SeverityLevel.X)`, right before `@DisplayName`.
`SeverityCoverageTest` fails the build when one is missing (a test without it would count as NORMAL).
The level says what breaks for a user of the shop if the test fails:

| Level | Use for | Examples |
|---|---|---|
| `BLOCKER` | the main flow cannot be done at all | login, register, checkout/invoice, cart CRUD, create/update/delete of a resource |
| `CRITICAL` | security, access and secondary main-flow steps | 401/403 checks, IDOR, stale tokens, lockout, PATCH, listing and search of created data, money and data integrity |
| `NORMAL` | validation with business impact | required fields, duplicates (409), unknown id (404), formats, quantity/price limits, JSON contracts |
| `MINOR` | boundaries and edge cases | text length inside/outside limits, report row counts, framework self-checks |
| `TRIVIAL` | cosmetic, nothing breaks for a user | 405 on a collection, unique image ids |

- A finding (`security-finding`, `known-issue`) gets the severity of the bug it pins, not of the test.
  If the API is fixed, a BLOCKER/CRITICAL finding fails and blocks the build until the test is updated.
- Quality gate (`allurerc.mjs`, Allure 3): the run fails when any BLOCKER or CRITICAL test is failed or broken
  (`maxFailures: 0`), or when there are no results. NORMAL/MINOR/TRIVIAL failures show in the report but do not
  block. Only the last attempt of a retried test counts. `mvn allure:report` ignores the gate's exit code, so
  CI runs `.allure/bin/allure quality-gate` (installed by the report step) as its own step after the report.
