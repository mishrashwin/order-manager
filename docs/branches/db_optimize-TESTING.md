# Branch Testing Guide: `db_optimize`

## Feature overview and testing objective
Validate the Vendor PO list query and company binary asset loading optimizations while preserving tenant boundaries, PO revisions, financial snapshots, and PDF output.

## Preconditions and test environment
- **Application/build:** Run focused tests from the `db_optimize` branch with Java 17 and Maven.
- **Environment/profile:** Automated tests use Mockito or the test profile with in-memory H2. Use local `order_manager_analysis_v2` only for manual SQL/runtime inspection.
- **Services/configuration:** No email service or production database is required. Never point test tooling at production.
- **Preconditions:** Keep `application-dev.properties` local-only; use synthetic fixture data.

## Required test data
- Company fixtures with distinct IDs, separate PO records, logo/signature bytes, and at least one issued PO with a revision.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| Company ADMIN | Authenticated tenant context | Company asset views and Vendor PO workflows |
| Other tenant | Separate company context | Verify PO repository/service restrictions |

## Test scenarios

### Positive test cases
#### DB-01 — Paginated Vendor PO list
Run `VendorPoControllerTest` and `VendorPoServiceTest`; verify page output, search, sorting, metadata, and summary behavior.

**Expected result:** Only the authenticated company's current revisions are listed; product summaries are loaded for page IDs.

#### DB-02 — Company asset loading and updates
Run `CompanyServiceTest` and `AdminControllerTest`.

**Expected result:** Ordinary Company loads avoid asset SQL; explicit asset views load bytes for the Company ID from the security context; logo and signature updates modify only uploaded asset columns.

### Negative validation scenarios
#### DB-03 — Missing Company and foreign tenant PO
Run missing-company asset lookup and cross-tenant PO service tests.

**Expected result:** Missing Company returns empty without an asset query; PO access outside the current tenant is rejected or absent.

### Authorization and tenant-isolation tests
#### DB-04 — Tenant-scoped asset view handoff
Run `AdminControllerTest.viewCompany_displaysActiveBillToAddress` with security context ID 5.

**Expected result:** Controller requests assets for Company ID 5. Company assets are not exposed by an independent user-supplied company ID endpoint.

### Regression tests
- [x] Issued PO remains immutable when creating a draft revision; copied binary and address snapshots are independent and totals remain preserved.
- [x] PDF integration output retains financial formatting and amount-in-words consistency.
- [x] Vendor PO list pagination/search behavior remains covered by the focused test suite.

### Database and migration verification
- [x] No migration or database-provider change is part of Phase 2. Prior local SQL observation: ordinary PO list SQL omits company logo/signature columns.

### PDF, export, and email checks
- [x] PDF integration tests run; email checks are not applicable to this optimization.

## Defect recording guidance
Record scenario ID, environment/build, role and tenant, exact steps, expected and actual result, evidence with sensitive data removed, and reproducibility. Never include credentials or production data.

## Test execution checklist
- [x] Preconditions and fixture data prepared.
- [x] Positive, negative, and applicable tenant boundary scenarios executed.
- [x] Regression and PDF checks executed.
- [x] No production database accessed.
- [x] Results below reflect actual execution.

## Test results

| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| Focused Phase 2 suite | Pass | Codex / 2026-12-02 | 79 tests, 0 failures/errors |
| SQL comparison / Neon transfer | Not run | Codex / 2026-12-02 | This prompt covered test validation only; no production access |

**Overall status:** Pass for Phase 2 focused test validation.

**Blockers or notes:** Broader suite not run. Phase 2 SQL/transfer evidence is inherited from the earlier implementation work; this test-only pass does not provide a new SQL or Neon measurement.

## Phase 3.1 — Urgent dashboard notifications

**Scenarios:** Use orders returned for the selected Company and inclusive `orderDate` range; retain the inclusive delivery cutoff, overdue deliveries, non-final statuses, and ascending delivery-date order. Exclude null/later delivery dates and final statuses. Empty result lists produce no notices.

**Execution:** `mvn "-Dtest=DashboardControllerTest,OrderServiceTest" test` — Pass, 26 tests, 0 failures/errors (2026-12-02).

**SQL comparison:** One tenant-scoped date-range order select remains; the separate urgent-order select was removed in code. Runtime SQL capture was blocked by the local dashboard redirecting to login without an authenticated tenant session. Neon transfer was not measured.

**Overall status:** Pass for focused Phase 3.1 tests.
