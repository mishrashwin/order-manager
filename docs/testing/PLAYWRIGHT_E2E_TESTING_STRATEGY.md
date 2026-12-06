# Order Manager — Playwright E2E Testing Strategy and Scope

**Document type:** Project-level testing strategy and implementation scope
**Project:** Order Manager Spring Web
**Initial implementation branch:** `playwright_e2e` (confirmed)
**Initial environment:** Local
**Browser coverage:** Chromium only
**Implementation approach:** Phased
**Status:** Phase 1 and Phase 2 completed; Phase 3 scope inspection completed and implementation pending; Phases 4–6 remain planned. This document remains the parent scope and acceptance reference.

---

## 1. Purpose

This document defines the complete direction, boundaries, architecture, phases, and acceptance criteria for introducing browser-based end-to-end (E2E) regression testing into Order Manager Spring Web using **Playwright for Java**.

The objective is to increase confidence that changes do not break existing user workflows before they are promoted to the deployment branch and ultimately to production.

Playwright is intended to complement the project's existing automated tests. It is not a replacement for JUnit, Mockito, MockMvc, Spring Boot integration tests, repository tests, or PostgreSQL-specific tests.

This is the parent reference document for the Playwright workstream. Each implementation phase must refer to this document and record its actual implementation and test evidence in the branch-specific development and testing documents required by the project's Development Documentation Standard.

## 2. Current project testing context

The repository already uses:

- Java 17.
- Spring Boot 3.3.x.
- Maven.
- JUnit 5 and Spring Boot Test.
- Mockito.
- MockMvc.
- Spring Security Test.
- H2 for selected test scenarios.
- PostgreSQL for deployed operation and PostgreSQL-specific behavior.
- Thymeleaf-rendered server-side pages.
- Spring Security form-based authentication.

The existing `docs/testing/TESTING_RULES.md` remains authoritative. Among other requirements, it calls for service tests, critical-flow integration tests, positive and failure-path coverage, and tenant-isolation verification. The documented target is greater than 90% code coverage.

The Playwright suite adds a real-browser layer for workflows that cannot be fully validated by mocked controller tests or template source assertions alone.

### 2.1 Existing test layers and the new layer

| Layer | Primary purpose | Existing / planned |
|---|---|---|
| Unit tests | Business logic, validation, edge cases | Existing |
| Controller tests | HTTP behavior, validation, authorization and redirects | Existing |
| Integration tests | Controller/service/repository/database interactions | Existing |
| PostgreSQL-specific tests | PostgreSQL behavior, migrations, concurrency and database guarantees | Existing for selected areas |
| Browser E2E tests | Real browser navigation, forms, sessions, rendered UI and user workflows | New |
| CI regression gate | Run required test layers before merge/release | Planned later phase |

A browser test must not duplicate every unit assertion. It should validate the critical user-visible workflow and the integration between browser, web application, security, services, and database.

## 3. Goals

The Playwright workstream must:

1. Run browser tests from the existing Maven project.
2. Use Playwright Java with JUnit 5.
3. Use Chromium as the only browser in the initial implementation.
4. Run locally against a dedicated, isolated E2E database.
5. Exercise the real Spring Security login/session flow.
6. Validate critical user journeys through the rendered application.
7. Verify role-based access and multi-tenant isolation through browser-visible behavior.
8. Detect important frontend regressions, including duplicate or unexpected network requests.
9. Capture useful diagnostics when a test fails.
10. Be opt-in so the existing normal Maven test command remains suitable for the current fast test suite.
11. Be repeatable and safe: test data must be controlled, isolated, and disposable.
12. Provide a foundation for a later CI pipeline and release gate.

## 4. Non-goals

The initial workstream will not:

- Replace or weaken existing JUnit, Mockito, MockMvc, integration, or PostgreSQL tests.
- Add browser testing to production runtime dependencies.
- Change production application behavior merely to make browser tests pass.
- Change the existing development configuration or database connection.
- Use the developer's ordinary development database as an E2E database.
- Connect automated destructive tests to Neon, staging, or production.
- Run destructive tests against the production Render service.
- Introduce Selenium, Cypress, a Node.js test project, or a second browser automation framework.
- Add Firefox or WebKit coverage in the initial scope.
- Introduce broad UI redesigns or unrelated application refactoring.
- Treat a passing browser suite as proof that every possible defect has been eliminated.
- Claim performance, load, security, or accessibility certification from functional E2E tests alone.

## 5. Technology decisions

### 5.1 Selected stack

| Concern | Decision |
|---|---|
| Language | Java 17 |
| Build | Existing Maven build |
| Browser automation | Playwright for Java |
| Test framework | Existing JUnit 5 |
| Browser | Chromium |
| Test execution | Maven Failsafe in an opt-in `e2e` profile |
| Application | Local Spring Boot application |
| Database | Dedicated local PostgreSQL E2E database |
| Test reports | Maven Surefire/Failsafe reports |
| Failure diagnostics | Screenshot, Playwright trace, browser console and failed-request details where practical |

Use compatible, explicitly pinned dependency/plugin versions after checking the project's dependency management and Maven compatibility. Do not use floating versions such as `LATEST`.

### 5.2 Why Playwright Java

Playwright Java fits the existing Java/Maven/JUnit project and can exercise the actual browser experience without introducing a separate JavaScript test project.

Its browser automation provides locator-based interactions, automatic waiting for actionable elements, browser context isolation, request/response observation, screenshots, and trace diagnostics.

### 5.3 Dependency isolation

All Playwright dependencies must be test-scoped. The E2E profile must not alter the production artifact's runtime dependency graph.

The standard `mvn test` execution must continue to run the existing test suite without requiring a browser installation or launching Chromium.

The E2E suite must run only when explicitly requested, for example:

```bash
mvn -Pe2e verify
```

The exact Maven lifecycle wiring and test naming convention must be confirmed during Phase 1.

## 6. Environment and database safety

### 6.1 Initial execution environment

The initial target is a developer's local machine:

- Start the application locally with a dedicated E2E Spring profile.
- Start or connect to a dedicated local PostgreSQL E2E database.
- Launch Chromium through Playwright.
- Run the browser scenarios against the local application.
- Capture test reports and failure artifacts locally.

### 6.2 Dedicated database requirement

The browser suite must use the dedicated local PostgreSQL database reserved exclusively for E2E testing, named:

```text
order_manager_e2e
```

This is the required database name for E2E execution.

The E2E database must:

- Be separate from the developer's normal development database.
- Be separate from any database used by existing tests unless isolation is explicitly demonstrated.
- Never resolve to the development database, Neon, staging, or production.
- Be configured using E2E-specific environment variables or an isolated E2E properties file.
- Use the project's Flyway migrations where appropriate.
- Have a documented reset/seed strategy.
- Contain only disposable test data.
- Be protected by a startup safety check that rejects known production/staging hosts and unexpected database names.

Do not run destructive reset, truncate, or cleanup operations until the connection has been validated as the dedicated E2E database.

### 6.3 Configuration isolation

Create E2E-specific test configuration only after inspecting the application's configuration precedence and startup behavior.

Possible location:

```text
src/test/resources/application-e2e.properties
```

This is a proposed location. Confirm whether the application packages or loads test resources in the intended way before implementation.

The E2E setup must not modify:

- `src/main/resources/application.properties`
- `src/main/resources/application-dev.properties`
- Existing local-only configuration
- Existing developer credentials or secrets
- Production Render environment variables
- Existing database records

Use environment variables for credentials. Never commit passwords, tokens, or real user credentials.

### 6.4 External integrations

The local E2E environment must not send real emails, SMS messages, payment requests, or other externally visible actions.

Inspect the application's integrations and define safe test doubles, disabled adapters, or local capture mechanisms only where required. Do not silently change production integration behavior.

## 7. Authentication, authorization, and session coverage

The browser suite must use the application's real authentication flow rather than relying only on `@WithMockUser`.

The existing login flow identified during repository inspection includes:

- Login page: `GET /login`.
- Login form fields: `username` and `password`.
- Authentication submission: `POST /login`.
- CSRF protection for form submissions.
- Failed login redirect to `/login?error` (with the application's supported reason parameter where applicable).
- Successful dashboard routing for ordinary tenant roles.
- Owner dashboard routing for the `OWNER` role.
- Logout through `POST /logout`.

These details must be rechecked against the current source before implementing the page objects and tests; they are not permission to hard-code assumptions if the application has changed.

Required scenarios:

1. Login page renders for an unauthenticated user.
2. Valid user credentials establish a session and reach the correct dashboard.
3. Invalid credentials show the expected error behavior.
4. Protected pages redirect or deny access when unauthenticated.
5. Logout invalidates the authenticated session.
6. A logged-out browser cannot revisit protected content through normal navigation.
7. Each supported role is routed and authorized correctly.
8. Owner access remains separate from tenant-company access.
9. Session expiry and long-running form behavior are covered in a later dedicated phase where the expected product behavior has been agreed.

Test credentials must be synthetic and local-only. Do not use real employee/customer accounts.

## 8. Test architecture and organization

Keep the browser suite under the existing test source tree. The following is a proposed structure and must be reconciled with actual package naming during Phase 1:

```text
src/test/java/com/example/ordermanager/e2e/
├── base/
│   └── PlaywrightTestBase.java
├── config/
│   └── E2EConfiguration.java
├── pages/
│   ├── LoginPage.java
│   ├── DashboardPage.java
│   ├── OrdersPage.java
│   ├── VendorsPage.java
│   └── VendorPoPage.java
├── auth/
│   └── AuthenticationE2EIT.java
├── dashboard/
├── orders/
├── products/
├── clients/
├── vendors/
├── vendorpo/
├── company/
└── support/
    ├── E2ETestData.java
    └── E2EDatabaseGuard.java

src/test/resources/
└── application-e2e.properties
```

Do not create empty packages or speculative abstractions in Phase 1. Add classes only when a phase needs them.

### 8.1 Browser lifecycle

- Use a shared Playwright/browser lifecycle where it is safe and efficient.
- Create an isolated browser context for each test or independently isolated scenario.
- Do not share cookies, local storage, session state, or authentication between unrelated tests.
- Close pages, contexts, browser, and Playwright resources reliably, including on failure.
- Keep tests deterministic and independent of execution order.
- Avoid parallel execution until database fixtures and test isolation have been proven safe.

### 8.2 Page Object Model

Use page objects for reusable navigation and user interactions where they reduce duplication.

Page objects must:

- Represent user-visible pages or meaningful page components.
- Use stable selectors such as accessible roles, labels, and stable test IDs where available.
- Avoid brittle selectors based on CSS layout, generated IDs, or incidental DOM structure.
- Keep assertions primarily in test classes, except for small page-state assertions that naturally belong to a page object.
- Avoid creating a generic framework that obscures what a test actually does.

Do not add production-only test IDs or alter application markup until a real selector limitation has been demonstrated and the smallest safe solution reviewed.

### 8.3 Test data and cleanup

- Use deterministic, uniquely identifiable synthetic records.
- Prefer creating fixtures through supported application flows or controlled test setup.
- Ensure test records belong to known test tenants.
- Clean up only records created by the current test or test run.
- Never delete or reset records outside the dedicated E2E database.
- Make tests repeatable when run more than once.
- Avoid reliance on pre-existing developer data or production-like IDs.

The exact seeding mechanism must be chosen after inspecting entity constraints, mandatory relationships, role setup, and Flyway migrations.

## 9. Test scope and functional coverage

Coverage will be introduced incrementally. The following is the complete intended functional scope; it is not a requirement to implement every scenario in Phase 1.

### 9.1 Authentication and application shell

- Login and logout.
- Role-based landing pages.
- Protected-route behavior.
- Navigation menu visibility by role.
- Company/tenant identity displayed in the shared application shell.
- Session behavior and session timeout scenarios after product behavior is confirmed.

### 9.2 Dashboard

- Dashboard loads for supported tenant roles.
- Key summary cards render.
- Date range or filter behavior works where present.
- Urgent-order notifications follow the application's date and status rules.
- Tenant-specific data is not mixed.
- Navigation from dashboard to related records works.

### 9.3 Orders

- Order list and detail navigation.
- Create order with valid data.
- Edit order and verify saved values.
- Validation errors for invalid or incomplete data.
- Product selection is restricted to the authenticated tenant.
- GST/base-price and total calculations are displayed consistently with the current business rules.
- Status transitions and final-status restrictions.
- Search, filtering, pagination, and sorting where present.
- PDF/export behavior where applicable.

### 9.4 Products

- Product list and details.
- Create and edit product where permitted.
- Validation and duplicate handling.
- Product selection in order and Vendor PO workflows.
- Tenant isolation and role permissions.

### 9.5 Clients

- Client list and details.
- Create and edit client.
- Validation and duplicate handling.
- Client/order relationships.
- Tenant isolation and role permissions.

### 9.6 Vendors

- Vendor list and details.
- Create and edit vendor.
- GSTN and relevant business details.
- Validation and duplicate handling.
- Vendor search and list behavior.
- Tenant isolation and role permissions.

### 9.7 Vendor Purchase Orders

This is a high-priority regression area because the module has significant business rules and recent frontend/backend optimizations.

Coverage must include, as applicable:

- Vendor PO list, search, pagination, and sorting.
- Create Vendor PO with valid items.
- Edit an existing Vendor PO.
- Add an existing product while editing.
- Product dropdown retention in edit mode.
- Quantity, rate, tax, charges, and total calculations.
- GST treatment and persisted financial snapshots.
- Revision behavior and immutable snapshot preservation.
- PO numbering and company/prefix sequence behavior at the appropriate database-test layer.
- Download and PDF rendering.
- Terms & Conditions modal behavior and save behavior.
- Vendor and company snapshot display.
- Role permissions and tenant isolation.
- Invalid, missing, and boundary-value input behavior.

Browser tests should validate user-visible calculations and workflows. PostgreSQL concurrency and sequence-allocation guarantees must remain covered by dedicated PostgreSQL tests; browser tests alone cannot prove database atomicity.

### 9.8 Company settings and assets

- Company details and address pages.
- Logo/signature display and update where permitted.
- Asset upload validation.
- Correct company asset visibility.
- No cross-tenant asset access.
- Existing Vendor PO snapshots remain unchanged when current Company assets are later changed, where that behavior is part of the product contract.

### 9.9 Other modules

Inspect the actual application navigation and role permissions before expanding into additional modules such as user management, owner administration, reports, imports, or exports. Add them to the detailed test inventory only after confirming the supported workflows and risk.

## 10. Frontend network and request regression checks

Playwright should be used to verify browser request behavior where request count or ordering is part of an optimization's acceptance criteria.

Initial high-value checks:

| Scenario | Expected behavior |
|---|---|
| Open `/vendors` without selecting the Vendor PO tab | No Vendor PO list request |
| Open `/vendors#vendor-po` | Exactly one initial Vendor PO list request |
| First successful Terms & Conditions modal opening | One settings GET |
| Reopen modal after successful load | No additional settings GET |
| Concurrent modal openings | One in-flight settings GET |
| Failed Terms & Conditions GET followed by retry | A subsequent opening can retry |
| Successful save followed by reopen | Updated values are displayed without an unnecessary refetch |

The exact endpoint paths and request methods must be verified from the current source before tests are authored.

Avoid brittle assertions on every incidental request. Assert only meaningful application requests whose count or behavior is a defined requirement.

## 11. Regression and business-safety requirements

All browser tests and fixtures must preserve the existing application contracts:

- Company-based tenant isolation.
- Role-based permissions.
- Owner-versus-tenant separation.
- Order and Vendor PO status transition rules.
- GST and accounting calculations.
- Immutable Vendor PO financial and buyer snapshots.
- Vendor PO revision and numbering behavior.
- Existing PDF generation and download behavior.
- Session and CSRF protections.
- Existing validation and error handling.

A test must not be made to pass by weakening authorization, validation, business rules, or application security.

When a browser test exposes a defect:

1. Reproduce it consistently.
2. Determine whether it is an application defect, test setup defect, or environment issue.
3. Add or update the appropriate lower-level test if business logic or backend behavior is involved.
4. Make the smallest reviewed change.
5. Rerun the focused test and relevant regression suites.
6. Record evidence and any limitation.

## 12. Diagnostics and reporting

On failure, capture as much useful evidence as practical:

- Playwright trace.
- Screenshot.
- Browser console errors.
- Failed network requests and relevant response status.
- Page URL and test name.
- Maven Surefire/Failsafe report.
- Application log excerpt with secrets and sensitive data removed.

Do not capture or publish passwords, session cookies, CSRF tokens, authorization headers, personal information, or real business data in artifacts.

Trace and screenshot retention should be configured to avoid unnecessary storage. Keep artifacts for failures by default; capture traces on retry if that mode is supported by the chosen Playwright version.

A test report must distinguish:

- Passed.
- Failed.
- Skipped.
- Blocked by environment or test-data setup.
- Not yet implemented.

Never mark an unexecuted test as passed.

## 13. Phased implementation plan

Each phase must be implemented and reviewed independently. Later phases must not be started until the preceding phase's exit criteria are met or an explicit exception is recorded.

### Phase 0 — Scope and repository baseline

**Objective:** Establish the agreed testing strategy and verify the exact code/configuration baseline.

Tasks:

- Add this parent scope document.
- Confirm active branch and working tree.
- Reinspect `pom.xml`, existing test naming, Maven plugins/profiles, and test resource layout.
- Reinspect Spring Security login, logout, CSRF, role routing, and protected routes.
- Inspect application configuration precedence and Flyway startup behavior.
- Inspect entity relationships and constraints needed for synthetic users, companies, and test records.
- Confirm a safe local PostgreSQL E2E database strategy.
- Identify external integrations that must be disabled or safely captured.

Exit criteria:

- No ambiguity about which local database will be used.
- No path from E2E configuration to development, staging, Neon, or production databases.
- Minimal Phase 1 file/dependency plan reviewed.
- Existing local configuration remains unchanged.

### Phase 1 — Playwright foundation and authentication smoke tests

**Objective:** Prove the framework can run reliably without changing production behavior.

Tasks:

- Add Playwright Java as a test-scoped dependency.
- Add an opt-in Maven `e2e` profile.
- Configure Maven Failsafe for E2E test naming and lifecycle.
- Add isolated E2E application configuration.
- Add a database safety guard.
- Add browser lifecycle and isolated context management.
- Install/use Chromium through Playwright.
- Add minimal login and authentication page objects only where useful.
- Add smoke tests for login page, valid login, invalid login, protected route, and logout.
- Capture a failure screenshot/trace.
- Document local prerequisites and commands.

Exit criteria:

- Existing `mvn test` behavior remains unchanged and does not launch a browser.
- `mvn -Pe2e verify` runs the E2E suite explicitly.
- E2E tests use only the dedicated local E2E PostgreSQL database.
- No existing development configuration is modified.
- Authentication smoke tests pass against the real local application.
- Failure diagnostics are generated and usable.
- Focused tests and relevant existing tests pass.
- Diff contains only reviewed E2E/test/documentation/build changes.

### Phase 2 — Core module navigation and read workflows

**Objective:** Verify core application navigation and read-only user journeys.

Initial targets:

- Dashboard.
- Orders list/detail.
- Products list/detail.
- Clients list/detail.
- Vendors list/detail.

Tasks:

- Build reusable page objects only as needed.
- Cover representative supported roles.
- Verify page rendering, navigation, search, pagination, and visible data.
- Verify tenant-specific records are shown only to the correct tenant.
- Prefer non-mutating scenarios where possible.

Exit criteria:

- Critical navigation and read workflows pass repeatedly.
- Test data is deterministic and isolated.
- No cross-test browser session leakage.
- No destructive cleanup outside the E2E database.

### Phase 3 — Critical business workflows

**Objective:** Exercise controlled create/edit workflows and business-critical calculations.

Initial targets:

- Order create/edit and GST display.
- Product/client/vendor create/edit as appropriate.
- Vendor PO create/edit/revision.
- Terms & Conditions modal and caching behavior.
- Company settings/assets.
- PDF download/rendering.
- Role and tenant negative cases.

Exit criteria:

- Positive and negative workflows pass.
- Test fixtures can be created and cleaned safely.
- Financial values and snapshots are asserted against established business rules.
- PostgreSQL-specific guarantees remain independently tested in PostgreSQL test suites.

### Phase 4 — Full browser regression and stabilization

**Objective:** Consolidate the selected high-value browser scenarios into a repeatable regression suite.

Tasks:

- Review coverage against the module inventory.
- Add high-risk gaps.
- Remove flaky timing assumptions and brittle selectors.
- Validate repeat execution and test isolation.
- Validate useful diagnostics.
- Measure suite runtime and identify unnecessarily slow setup.
- Document unsupported or intentionally excluded workflows.

Exit criteria:

- Agreed critical workflows run consistently across repeated local executions.
- Flaky tests are fixed or explicitly quarantined with a reason and owner.
- Test inventory and progress documents reflect actual status.
- The suite does not depend on developer-specific pre-existing data.

### Phase 5 — CI integration and release gate

**Objective:** Run browser regression automatically before changes are promoted.

Tasks:

- Add GitHub Actions workflow for the existing Maven test suite and E2E suite.
- Provision a disposable PostgreSQL service/database for CI.
- Install Chromium and required Playwright browser dependencies.
- Cache Maven dependencies where appropriate.
- Publish test reports and failure artifacts safely.
- Make required checks mandatory for the relevant protected branch.
- Document rerun and failure triage procedures.

Exit criteria:

- CI runs on the agreed PR/push events.
- The database is disposable and isolated per run.
- Failures block merge where branch protection is configured.
- Artifacts do not expose secrets or sensitive business data.
- Existing non-E2E workflows remain available and understandable.

### Phase 6 — Staging acceptance and production release process

**Objective:** Introduce browser testing into a controlled deployment process.

This phase is deliberately later than the initial local implementation.

Tasks:

- Define a separate staging environment and isolated staging database.
- Deploy candidate builds to staging.
- Run safe smoke/regression tests against staging.
- Keep destructive test data and test users isolated.
- Define promotion criteria from staging to production.
- Define rollback to the last known-good production deployment.
- Keep production automated tests read-only and limited to explicitly approved smoke checks.

Exit criteria:

- Staging and production configuration are separated.
- No destructive E2E test can target production.
- Promotion and rollback procedures are documented and tested.
- Production release requires the agreed automated checks and acceptance evidence.

## 14. Execution commands

The exact commands must be finalized in Phase 1 after Maven profile wiring is implemented.

Intended command contract:

```bash
# Existing fast/current test suite; no browser launch
mvn test

# Explicit browser E2E suite through the E2E Maven profile
mvn -Pe2e verify
```

If the E2E profile is designed to include the full existing test suite before browser tests, document that behavior clearly. Do not silently cause the standard `mvn test` command to become slower or dependent on Chromium.

## 15. Acceptance criteria for the complete workstream

The Playwright workstream is complete only when:

- The parent strategy and phase-specific documentation are current.
- The existing unit/controller/integration/PostgreSQL test layers remain intact.
- Playwright Java is test-scoped and Chromium is the selected browser.
- The E2E suite is opt-in and repeatable.
- Local E2E execution uses a dedicated PostgreSQL database.
- Existing local configuration and production code have not been changed merely for test convenience.
- Authentication, role routing, and session behavior have meaningful browser coverage.
- Critical user workflows have meaningful browser coverage.
- Tenant isolation and permission boundaries have negative tests.
- Critical Vendor PO and Order workflows have regression coverage.
- Network-request regression checks cover the explicitly selected frontend optimizations.
- Failures produce useful diagnostics without leaking secrets.
- CI can run the suite against an isolated database and block failed PR checks.
- Staging acceptance and production promotion/rollback boundaries are documented.
- All reported results are based on actual execution evidence.

Passing this suite increases confidence; it does not guarantee that every production defect has been eliminated.

## 16. Engineering rules for all phases

Every phase and IDE-agent task must follow these rules:

1. Read this document before implementation.
2. Read `docs/testing/TESTING_RULES.md`.
3. Read relevant architecture/backend and multi-tenant rules before changing related behavior.
4. Read `docs/DEVELOPMENT_DOCUMENTATION_STANDARD.md`.
5. Inspect the actual current source before assuming route names, selectors, entity constraints, roles, or configuration behavior.
6. Propose the smallest safe change before editing.
7. Do not modify production code unless a demonstrated application defect requires it and the user explicitly approves that implementation scope.
8. Do not modify existing local configuration.
9. Do not connect E2E tests to production, Neon, or a shared developer database.
10. Do not stage, commit, push, merge, or deploy unless explicitly instructed.
11. Add a brief purpose comment to each new or materially changed method, consistent with the project's engineering preference.
12. Add positive and failure-path tests for new behavior.
13. Preserve tenant isolation, role checks, CSRF, accounting, GST, PO revision/numbering, and PDF contracts.
14. Run focused tests first, then relevant broader regression tests.
15. Inspect the final diff for unrelated formatting or configuration changes.
16. Report changed files, commands executed, test results, and known limitations.
17. Stop and report blockers rather than weakening tests or bypassing safety checks.

## 17. Documentation and progress tracking

This file is the parent strategy. It must remain the source of truth for the complete Playwright direction.

For the implementation branch, follow `docs/DEVELOPMENT_DOCUMENTATION_STANDARD.md` and create the paired branch documents using the exact branch name:

```text
docs/branches/playwright_e2e.md
docs/branches/playwright_e2e-TESTING.md
```

Also:

- Register the branch documents in `docs/branches/README.md`.
- Update `docs/testing/TEST_PROGRESS.md` with actual Playwright infrastructure and execution progress.
- Update `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` only where the existing test-case inventory needs corresponding references or links.
- Update the root README only if the testing setup changes developer setup, supported commands, or project contribution/release guidance.
- Update this parent document when an architectural decision or approved scope changes. Record why and when.

The phase-specific development document records what was implemented. The phase-specific testing document records how to run and observe it. Neither should duplicate this entire parent strategy.

## 18. Decision log

| Decision | Current position |
|---|---|
| Browser automation | Playwright |
| Language/API | Playwright Java |
| Test framework | JUnit 5 |
| Browser coverage | Chromium only |
| Initial environment | Local |
| Database | Dedicated local PostgreSQL E2E database |
| Maven execution | Separate opt-in `e2e` profile |
| E2E lifecycle | Maven Failsafe, subject to Phase 1 compatibility check |
| Production code changes | Not in scope for framework setup |
| Existing local configuration changes | Prohibited |
| Production E2E tests | No destructive tests; read-only smoke tests only if later approved |
| CI | Later phase |
| Staging integration | Later phase |
| Implementation | Phased |
| Commit/push | Only with explicit user approval |

---

**End of parent scope document.**
