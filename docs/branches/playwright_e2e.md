# Branch: `playwright_e2e`

## Branch and objective
- **Branch name:** `playwright_e2e`
- **Feature / development objective:** Establish an opt-in Playwright Java foundation and real-browser authentication smoke tests against a protected local PostgreSQL E2E database.
- **Status / dates:** Phases 1 and 2 implemented and validated; started 2026-12-06.

## Problem statement
The project needs an isolated browser test layer that exercises the actual Spring Security login and session flow without changing production behavior or the normal Maven test command.

## Scope
- **Included:** Test-scoped Playwright Java, opt-in Maven Failsafe profile, E2E test configuration and database safety guard, Chromium lifecycle and diagnostics, authentication smoke tests, and phase documentation.
- **Excluded:** Production Java/configuration changes, database reset/cleanup, non-local databases, other browsers, broader user journeys, CI, and existing test behavior changes.

## Features implemented
- [x] Add the opt-in Playwright Java/Failsafe execution path.
- [x] Add the pre-refresh local E2E PostgreSQL safety guard and isolated test configuration.
- [x] Add Chromium authentication smoke tests with failure artifacts.

## Technical implementation summary
`pom.xml` adds test-scoped Playwright Java 1.65.0 and an `e2e` profile using Maven Failsafe 3.6.1. The profile skips Surefire and selects only `*E2EIT.java`; standard `mvn test` remains unchanged. Test resources configure `application-e2e.properties`, a pre-refresh guard that accepts only numeric loopback addresses, the expected port, exact database, and `e2e` profile, plus a WebClient transport that returns local synthetic responses. `PlaywrightTestBase` manages Chromium and per-test contexts, blocks browser requests outside the local application, and captures failure screenshots/traces. Authentication tests use synthetic JDBC fixtures and the real login/logout forms. Parent scope: [`../testing/PLAYWRIGHT_E2E_TESTING_STRATEGY.md`](../testing/PLAYWRIGHT_E2E_TESTING_STRATEGY.md).

## Database and entity changes
No application schema or migration changes. Tests use only the dedicated local `order_manager_e2e` database and synthetic tenant/user records.

## API, controller, and service changes
None. The tests exercise existing login, dashboard, and logout routes.

## UI, template, and static asset changes
None. Browser selectors use existing login controls.

## Business rules and validations
No changes. Fixtures satisfy current company approval, account activation, enabled status, and uniqueness requirements.

## Security and tenant isolation
No security changes. Tests use the real CSRF-protected form login; a test-side pre-refresh guard requires the E2E profile, a loopback PostgreSQL host, expected port, and exact database name.

## Configuration changes
Add only test resources for the E2E profile. Do not modify existing local configuration. Disable keep-alive and route the email HTTP client to a test-only no-network exchange function.

## Migration details
None. Flyway applies the existing migrations only to the dedicated empty local E2E database.

## Dependencies and prerequisites
Java 17, Maven, local PostgreSQL, an empty `order_manager_e2e` database, E2E-specific credentials, and Playwright-managed Chromium.

## Known limitations
- Phase 1 covers authentication smoke behavior only; broader role matrix and tenant-isolation browser workflows are deferred.
- Existing browser test screenshots and traces can contain rendered test data; use synthetic values only.

## Future enhancements
Continue with the next approved phases in the parent strategy, including navigation, workflows, tenant boundaries, and CI.

## Related commits and PRs
- Not available yet.

## Documentation updates
- [x] Root README updated with the opt-in local browser test setup and command.
- [x] Testing rules and test progress updated; no controller/service test inventory changes apply.
- [x] Paired testing guide updated: [`playwright_e2e-TESTING.md`](playwright_e2e-TESTING.md)

## Decisions and outcomes
- **Decision:** Keep all Playwright classes test-scoped and invoke them only through Failsafe in the `e2e` profile.
- **Phase 1 outcome:** Authentication E2E tests passed (5); database guard tests passed (6); combined E2E result was 11 passed, 0 failures, 0 errors, 0 skipped. The standard Maven suite passed (410 tests, 0 failures/errors, 3 skipped). Chromium installed and launched; manual screenshot/trace artifacts were created.

## Implementation and validation record
- 2026-12-06: Added Phase 1 framework, guard, authentication scenarios, and documentation. No production Java or existing local configuration was changed. No database reset or cleanup was performed.

## Separate security fix — tenant-owned edit form lookups
- **Objective:** Prevent direct navigation to another Company's Client, Product, or Vendor edit URL from rendering that record.
- **Implementation:** Client and Vendor gain company-scoped service lookups; all three edit GET routes derive Company ID from `SecurityContextHelper`, call tenant-scoped lookup, and redirect to the collection when no owned record matches. Product reuses its existing scoped lookup.
- **Regression coverage:** Controller tests cover owned form rendering/return navigation and foreign-ID redirects with no entity model data. Client and Vendor service tests cover scoped owned and no-match results. No database schema, migration, production configuration, or integration behavior changed.
- **Documentation:** Multi-tenant and backend security rules now require scoped ID lookups for tenant edit forms. Root README update is not applicable because this is a security enforcement correction with no setup or capability change.

## Historical security-fix execution attempt — browser result superseded
- Added company-scoped lookups and safe redirects to Client, Product, and Vendor edit GET routes. Added unit/controller regressions and Playwright E2E regressions using two synthetic tenants and the real login form.
- Focused unit/controller/service tests: Pass, 55/55. Standard suite: Pass, 420 tests; 0 failures/errors, 3 skipped.
- E2E database guard tests: Pass, 6/6. Authentication E2E: Blocked at context startup (5 errors); focused edit-lookup E2E: Blocked at context startup (3 errors). E2E credentials were unset; the local PostgreSQL server rejected the unresolved placeholder username before Flyway obtained a connection. No test fixtures or schema changes were applied. Browser assertions and failure artifacts were therefore not exercised.
- No README update applies: this internal access-control correction does not change setup or user-facing capability. No database migration or production configuration change was made.

## Phase 2 — Core module read-only E2E implementation (2026-12-06)
- Added `CoreModulesReadOnlyE2EIT` using the existing Chromium lifecycle, isolated per-test contexts, `LoginPage`, Spring `e2e` profile, and database guard.
- The class seeds two synthetic companies (USER and ADMIN accounts) with 11 current Clients, Products, Vendors, and Orders each, plus one historical Order, and a third empty tenant. Fixtures are inserted only into `order_manager_e2e`; no cleanup or destructive SQL is used.
- Browser scenarios cover dashboard navigation and client-side order search; tenant-scoped list content, server search, pagination, and empty states; order date filtering; foreign Order direct edit URL denial; and USER/ADMIN page/action authorization. The existing 3 direct Client/Product/Vendor edit URL security tests remain selected by the full E2E profile.
- Source inspection found no standalone read-only details routes for Orders, Products, Clients, or Vendors. The dashboard has a double-click Order Details modal, but its Bootstrap bundle is loaded from a CDN that the E2E network isolation intentionally blocks; that modal and Product-to-Order edit links are excluded from this read-only phase.
- No production code, production configuration, migrations, or build dependencies were changed. Root README update is not applicable because this adds test coverage only.
- Historical validation attempt: E2E source compilation passed; database guard passed (6/6); standard suite passed (420 tests, 0 failures/errors, 3 skipped). The Phase 2 browser suites were blocked in that execution because the shell lacked `E2E_DB_USERNAME` and `E2E_DB_PASSWORD`. This attempt was superseded by the completed validation below.


### Final Phase 1/2 validation
- Phase 1 authentication: **5 passed**; database guard: **6 passed**; combined E2E: **11 passed**, 0 failures, 0 errors, 0 skipped.
- Phase 1 standard suite: **410 passed**, 0 failures, 0 errors, 3 skipped.
- Phase 2 focused Core Modules suite: **4 passed**, 0 failures, 0 errors, 0 skipped.
- Combined E2E suite: **18 passed**, 0 failures, 0 errors, 0 skipped.
- Phase 2 standard suite: **420 passed**, 0 failures, 0 errors, 3 skipped.
- git diff --check: **Pass**.
- These are previously reported results; tests were not rerun while correcting this documentation.
