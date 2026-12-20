# Branch Testing Guide: `playwright_e2e`

## Feature overview and testing objective
Run real Chromium authentication smoke tests against the local Spring Boot application and a dedicated local PostgreSQL database. This guide complements the [parent Playwright strategy](../testing/PLAYWRIGHT_E2E_TESTING_STRATEGY.md).

## Preconditions and test environment
- **Application/build:** Java 17, Maven 3.10+, current `playwright_e2e` branch.
- **Environment/profile:** E2E tests explicitly activate the `e2e` Spring profile.
- **Services/configuration:** Local PostgreSQL only; empty database named exactly `order_manager_e2e`; E2E credentials supplied through `E2E_DB_USERNAME` and `E2E_DB_PASSWORD` (and optional `E2E_DB_PORT`, default 5432).
- **Preconditions:** No Neon, staging, production, development, or shared test database is permitted. The pre-refresh guard must accept only the configured local loopback PostgreSQL endpoint and exact database name. Do not manually reset or truncate the database.
- **Browser:** Install Playwright-managed Chromium once with `mvn -Pe2e "-Dexec.mainClass=com.microsoft.playwright.CLI" "-Dexec.args=install chromium" "-Dexec.classpathScope=test" org.codehaus.mojo:exec-maven-plugin:3.5.0:java`. Failsafe sets `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1` so tests use that installed browser without downloading during execution.

## Required test data
The E2E suite creates uniquely named synthetic company and tenant user fixtures in the dedicated database. The company is active and approved; the user is enabled with a BCrypt password. No real account data is used.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| Synthetic tenant `USER` | Access to `/dashboard` and tenant pages | Real form login, protected-route behavior, and logout |

## Test scenarios

### Positive test cases

#### AUTH-E2E-01 â€” Login page renders
1. Open `/login` in a fresh browser context.
2. Observe the username, password, and submit controls.

**Expected result:** Login page renders with the expected form controls.

#### AUTH-E2E-02 â€” Valid tenant login
1. Open `/login` in a fresh browser context.
2. Submit the generated synthetic username and password through the visible form.

**Expected result:** The real CSRF-protected form establishes a session and routes to `/dashboard`.

#### AUTH-E2E-03 â€” Logout invalidates session
1. Log in using the visible form.
2. Submit the application's logout form/button.
3. Navigate to `/dashboard` again.

**Expected result:** Logout returns to the login page, and the subsequent protected navigation requires authentication.

### Negative validation scenarios

#### AUTH-E2E-04 â€” Invalid credentials
1. Open `/login` and submit an incorrect password for the synthetic username.

**Expected result:** Browser returns to `/login?error` and the login error is visible; no authenticated dashboard is reached.

### Authorization and tenant-isolation tests

#### AUTH-E2E-05 â€” Anonymous protected-route redirect
1. In a fresh unauthenticated context, navigate directly to `/dashboard`.

**Expected result:** The application redirects to `/login` and does not display dashboard content.

### Regression tests
- [ ] Existing normal `mvn test` execution remains unchanged and does not launch Chromium.
- [ ] E2E tests use a new browser context for each scenario.
- [ ] Failures produce screenshot and Playwright trace artifacts.

### Database and migration verification
- [ ] E2E profile starts only against loopback PostgreSQL database `order_manager_e2e`.
- [ ] Flyway applies the existing migrations to that database.
- [ ] No reset, truncate, or cleanup SQL is executed.

### PDF, export, and email checks
- Not applicable to Phase 1. Email delivery is prevented from making network calls by test-only HTTP configuration.

## Defect recording guidance
Record scenario ID, environment/build, role and synthetic tenant, steps, expected/actual result, artifact paths, severity, and reproducibility. Do not include credentials or secrets.

## Historical Phase 1 execution checklist - superseded by final results below
- [ ] E2E database and credentials prepared.
- [x] Browser binary installed and Chromium launch verified.
- [ ] Positive and negative authentication scenarios executed (blocked: E2E credentials are not configured).
- [x] Guard acceptance/rejection cases verified.
- [x] Screenshot and trace artifact creation inspected using a local browser smoke check.
- [ ] Results below match actual execution.

## Test results

| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| Dependency resolution and E2E source compilation | Pass | Codex / 2026-12-06 | `mvn -DskipTests dependency:resolve`; `mvn -Pe2e -DskipTests test-compile` |
| Existing Maven test suite | Pass | Codex / 2026-12-06 | `mvn test`: 410 tests, 0 failures/errors, 3 skipped across 57 suites |
| Database safety guard | Pass | Codex / 2026-12-06 | `mvn -Pe2e -Dit.test=E2EDatabaseGuardE2EIT verify`: 6 tests, 0 failures/errors |
| Chromium install and launch | Pass | Codex / 2026-12-06 | Playwright Chromium 1.65.0 browser launch succeeded |
| Screenshot and trace creation | Pass | Codex / 2026-12-06 | `target/e2e-artifacts/manual-smoke.png` (5,943 bytes); `manual-smoke.zip` (5,550 bytes) |
| Authentication E2E scenarios | Blocked | Codex / 2026-12-06 | `E2E_DB_USERNAME` and `E2E_DB_PASSWORD` are unset; app was not started and no DB was contacted |

**Historical status:** Blocked in that execution (framework, guard, existing suite, and browser diagnostics validated; app authentication scenarios could not start without local E2E database credentials). The final results below supersede this attempt.

**Blockers or notes:** PostgreSQL accepts connections on loopback port 5432, but no E2E credentials are configured. No connection was made to any database. The failure artifact path was verified via a local Playwright capture smoke check; no application E2E failure was induced because the app/database could not safely start.

## Separate security fix — edit form tenant boundaries
### Scenarios
- For each Client, Product, and Vendor edit GET, an owned ID displays the original edit form with its entity model and allowed return path.
- For each module, a foreign tenant ID redirects to the corresponding collection and does not expose the entity in the model. Product must not load its vendor form choices after the scoped miss.
- Service coverage verifies Client and Vendor repository lookups include both ID and Company ID; Product controller uses the pre-existing Company-scoped Product service method.

### Historical execution status before validation
- Controller/service regression results were pending at the time of this historical entry; the focused and standard results are recorded below.
- Browser E2E was pending safe credential availability at the time of this historical entry. Do not use the development database as fallback.
- Schema migrations, PDF, export, email, and write workflows: not applicable; this fix changes read-only edit-form lookup only.

### Historical Phase 1 execution attempt — superseded

| Scenario / area | Status | Evidence |
|---|---|---|
| Client/Product/Vendor controller and service tests | Pass | 55 tests, 0 failures/errors/skips; command recorded in `docs/testing/TEST_PROGRESS.md` |
| Existing standard Maven test suite | Pass | 420 tests, 0 failures/errors, 3 skipped |
| E2E database guard | Pass | 6 guard cases passed in `mvn -Pe2e verify` |
| Tenant edit URL browser scenarios | Blocked | 3 E2E cases compiled and selected, but context startup failed because `E2E_DB_USERNAME` and `E2E_DB_PASSWORD` are unset; no browser assertion or fixture insert ran |
| Existing authentication E2E suite | Blocked | 5 test cases errored during Spring context startup for the same missing dedicated credentials |
| E2E screenshots/traces | Not run | Browser methods did not start; no artifacts were expected |
| Database impact | None observed | Local PostgreSQL rejected Flyway authentication before it acquired a connection; no fixture SQL or migration execution occurred |

The E2E commands must be rerun with credentials for the local `order_manager_e2e` database. Never substitute development, staging, Neon, or production credentials.

## Historical pre-Phase 2 baseline — superseded
- Latest E2E baseline supplied for this work: authentication 5 passed, database safety guard 6 passed, and Client/Product/Vendor direct edit URL security 3 passed; total **14 passed, 0 failures, 0 errors, 0 skipped** (`mvn -Pe2e verify`, BUILD SUCCESS).
- The three tenant edit lookup scenarios navigate the real Chromium browser directly to each tenant's owned and foreign Client, Product, and Vendor edit URL after real form login; the owned field value is checked, and a foreign URL redirects to the list without showing the foreign marker.
- The currently available shell does not expose `E2E_DB_USERNAME` or `E2E_DB_PASSWORD`; preserve the reported baseline, but reruns in this shell require those dedicated credentials.

## Phase 2 — Core module read-only browser regression

### Fixture and role setup
- `CoreModulesReadOnlyE2EIT` creates one approved active tenant with a `USER`, one with an `ADMIN`, and one empty `USER` tenant. Each populated tenant receives 11 unique current-dated Client, Product, Vendor, and Order records plus one 90-day-old Order. Product rows reference a same-company Vendor; Orders reference same-company Clients.
- Data is inserted directly by test setup with parameterized JDBC statements only into guarded `order_manager_e2e`. Fixtures are unique per class run. Tests perform no form submission, deletion, status change, reset, or cleanup.
- Each test gets the base class's new Chromium context and logs in through the real CSRF-protected login form.

### Scenarios implemented
- **CORE-E2E-01:** USER and ADMIN navigate from Dashboard to each list; only the current tenant's markers appear. USER lacks list Delete controls; ADMIN sees them and can open the admin-only read-only Vendor upload management page.
- **CORE-E2E-02:** Each tenant paginates all four lists (10 rows then 1) and searches for a unique owned record; no foreign marker appears on either page or in results.
- **CORE-E2E-03:** Dashboard shows only the current tenant's 11 in-range orders; its existing in-page search filters to one matching Order.
- **CORE-E2E-04:** Order list and Dashboard date filters show a tenant's historical Order only when the requested range includes its date.
- **CORE-E2E-05:** An authenticated tenant cannot reach another tenant's Order through the direct `/orders/edit/{id}` URL. The existing Phase 1/security browser class continues covering owned and foreign `/clients/edit/{id}`, `/products/edit/{id}`, and `/vendors/edit/{id}` URLs.
- **CORE-E2E-06:** An empty tenant sees the actual Orders, Clients, Products, and Vendors empty states and an empty Dashboard.

### Scope notes
- Controller inspection found no separate read-only detail route for Orders, Products, Clients, or Vendors. The Dashboard's double-click Order Details modal exists, but its Bootstrap bundle comes from a CDN blocked by the E2E network-isolation route; its modal behavior is not covered here. Product-to-Order links target an edit form and are excluded by the read-only boundary.
- Vendor PO, create/edit/delete submissions, financial operations, PDF generation, and external integration calls are not covered.

### Commands
```powershell
mvn -Pe2e "-Dit.test=CoreModulesReadOnlyE2EIT,TenantEditLookupSecurityE2EIT" verify
mvn -Pe2e verify
mvn -Pe2e "-Dit.test=E2EDatabaseGuardE2EIT" verify
mvn test
```

### Historical Phase 2 blocked attempt — superseded
| Area | Status | Evidence |
|---|---|---|
| Phase 2 E2E source compilation | Pass | `mvn -Pe2e -DskipTests test-compile` completed successfully (formatter skipped to preserve unrelated pre-existing source formatting) |
| Focused Phase 2 browser suite | Blocked / not run | E2E DB credentials are absent from the current shell; do not fall back to another database |
| Complete E2E suite | Blocked / not run | Same missing credentials; latest previously supplied Phase 1/security baseline is 14 passed, 0 failures/errors/skips before Phase 2 tests |
| Database safety guard | Pass | 6 tests, 0 failures/errors/skips |
| Existing standard Maven suite | Pass | 420 tests, 0 failures/errors, 3 skipped |
| Failure screenshots/traces | Not run for Phase 2 | Browser test methods were not started without the dedicated DB credentials |

**Historical status:** Phase 2 browser validation was blocked in that attempt because the Maven process lacked E2E-only local PostgreSQL credentials. The final results below supersede this attempt.

### Exact Phase 2 validation commands in this shell
- Source compile: `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dformatter.skip=true" -DskipTests test-compile` — Pass.
- Database guard: `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dit.test=E2EDatabaseGuardE2EIT" "-Dformatter.skip=true" verify` — Pass, 6/6.
- Standard suite: `mvn -s target/maven-settings-e2e.xml "-Dformatter.skip=true" test` — Pass, 420 tests; 0 failures/errors, 3 skipped.
- Focused Phase 2 and complete E2E commands were not started because E2E credentials were absent. Once available, use `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dit.test=CoreModulesReadOnlyE2EIT,TenantEditLookupSecurityE2EIT" "-Dformatter.skip=true" verify` and `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dformatter.skip=true" verify` respectively.

## Search locator correction â€” 2026-12-06

### Change
- Inspected the live templates: the Orders list has a text search input and a hidden `search` input in its separate date form. Clients, Products, and Vendors expose their text search input in a GET form as well.
- Updated `assertModuleList()` to locate `input[type='text'][name='search']` inside the GET form whose action matches the module path, and to assert that locator is visible before filling it. Search submission and the result count/owned-versus-foreign assertions remain in place for every module and both populated tenants.
- No production source or template was changed. Existing tenant visibility, pagination, date filters, empty states, related Client/Vendor assertions, role assertions, and direct URL checks remain unchanged.

### Actual validation
| Command | Result |
|---|---|
| `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dit.test=CoreModulesReadOnlyE2EIT" "-Dformatter.skip=true" verify` | Build failed before browser tests: 1 Failsafe initialization error; Spring/Flyway could not authenticate to loopback PostgreSQL because `E2E_DB_USERNAME` was unresolved. No search assertion ran. |
| `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dformatter.skip=true" verify` | Build failed: 15 test invocations, 0 assertion failures, 9 errors, 0 skipped. Breakdown: Authentication 5 errors, Core Modules 1 initialization error (the context failed before the 4 browser methods), DB guard 6 passed, tenant edit security 3 errors. Root cause is the same local PostgreSQL authentication failure. The guard accepted the exact loopback E2E URL; no other DB host/profile was used. |
| `mvn -s target/maven-settings-e2e.xml "-Dformatter.skip=true" test` | BUILD SUCCESS: 420 tests, 0 failures, 0 errors, 3 skipped. |
| `git diff --check` | Pass. |

`E2E_DB_PASSWORD` is also absent from this shell. Playwright browser methods did not start, so screenshot/trace capture and the search assertion are not runtime-verified in this execution. This is an environment blocker, not a passing focused browser run. The previously supplied 14/14 E2E result is an earlier baseline and does not validate the changed locator.

## Final Phase 1/2 validation and application findings - 2026-12-06

This entry supersedes the earlier Phase 2 blocked/not-run summaries above. The latest completed execution results were confirmed after those entries:

| Suite | Result |
|---|---|
| Focused `CoreModulesReadOnlyE2EIT` | Pass: 4 passed, 0 failures, 0 errors, 0 skipped. Search locator executed in the core module tests. |
| Complete `mvn -Pe2e verify` | Pass: 18 passed, 0 failures, 0 errors, 0 skipped. Includes authentication (5), Core Modules (4), database guard (6), and tenant edit URL security (3). |
| Standard `mvn test` | Pass: 420 passed, 0 failures, 0 errors, 3 skipped. |
| Phase 1 authentication plus database guard | Pass: 11 total; authentication 5 and guard 6, 0 failures/errors/skips. |
| Phase 1 standard Maven suite | Pass: 410 passed, 0 failures, 0 errors, 3 skipped. |
| git diff --check | Pass. |

### Separately tracked application findings (not fixed in Phase 2)

1. **Generic exception response serialization - open production finding.** The latest Core Modules report records `GlobalExceptionHandler.handleGeneric(Exception, WebRequest)` failing to serialize the response map's `LocalDateTime timestamp`. The JSR-310 Jackson module is present at runtime, but the MVC response mapper did not serialize this value. The captured report does not identify the original request URI or original exception, so the trigger remains unconfirmed. No handler, Jackson, or production code was changed during this investigation. Recommended separate follow-up: capture the original exception type/path safely and fix/test the handler serialization after review.
2. **Collection-fetch pagination - open performance finding.** The latest report contains 11 Hibernate `HHH90003004` warnings. The affected paginated Order repository methods are `OrderRepository.findByCompanyId(Long, Pageable)`, `OrderRepository.searchOrders(...)`, and `OrderRepository.findByCompanyIdAndOrderDateBetween(..., Pageable)`, each using an entity graph that fetches `orderItems` and `orderItems.product`. The current Orders list/search/date/pagination E2E scenarios exercise the date-range and search methods. Hibernate paginates these collection fetches in memory, which may increase query result volume, memory use, and latency as tenant data grows. No repository query behavior was changed during this investigation. Recommended separate follow-up: measure against representative data and review a two-step/page-ID fetch strategy.

Neither application finding was modified during the investigation. Both warnings remain visible in the test logs and are documented here for separate tracking. Phase 2 implementation and test validation are complete; the findings remain open for separate review.


These are previously reported validation results. No test suite was rerun while updating this guide.
# Hibernate pagination runtime follow-up (2026-12-20)

- Fresh PostgreSQL-backed Playwright run completed two Orders scenarios with zero failures, errors, or skips. The Failsafe XML report is under target/failsafe-reports/TEST-com.example.ordermanager.e2e.core.CoreModulesReadOnlyE2EIT.xml.
- Hibernate SQL and query diagnostics are in target/p2-postgres-orders-e2e-final.log. No HHH90003004 match was present. Page SQL used database offset/fetch and item summaries used one order_id IN query for page IDs.
- Scenarios covered unfiltered and all-history fallback, search-only, date-only, combined filters, and second-page navigation. The earlier 11-warning finding describes the older source snapshot; the current runtime did not reproduce it.
