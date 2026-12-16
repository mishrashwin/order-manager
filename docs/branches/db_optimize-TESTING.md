# Branch Testing Guide: `db_optimize`

## Feature overview and testing objective
Validate database optimizations and the order line price binding correction. Preserve tenant boundaries, order line GST-inclusive totals across create/list/edit, Vendor PO revisions, financial snapshots, and PDF output.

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

## Phase 3.2 — Dashboard lightweight DTO projection

### Objective and data fields
Verify the dashboard retains the current card, modal, search, and urgent-notice output while reading only order ID, client name, product/quantity fallback, total amount, PO number, status, order/delivery dates, and note. Item summaries use stored product name and quantity, ordered by item ID ascending. Product entity fields and binary columns are not used by the dashboard.

### Scenarios
- **DASH-03 positive:** Run `OrderServiceTest.getDashboardOrdersByCompanyIdAndDateRange_batchesItemSummaries`; assert tenant/date-scoped projection results receive item summary values from one batch call for all result IDs.
- **DASH-03 empty/negative:** Run `OrderServiceTest.getDashboardOrdersByCompanyIdAndDateRange_emptyOrdersSkipsBatchQuery`; an empty range returns no rows and issues no item batch query.
- **DASH-03 item ordering/fallback:** Run `DashboardOrderProjectionRepositoryTest.dashboardProjections_selectScalarsAndOnlyReturnedTenantOrderItems` and `OrderServiceTest.getDashboardOrdersByCompanyIdAndDateRange_emptyItemRowsUseLegacySummary`; rows inserted with IDs out of sequence render ascending by ID with names paired to quantities, and no item rows use the legacy order-level summary.
- **DASH-04 urgent regression:** Run `OrderServiceTest.getUrgentDashboardOrders_preservesEligibilityAndOrdering`; overdue through `today + 7` remain sorted ascending, null/later delivery dates and final statuses are excluded.
- **Controller/UI model regression:** Run `DashboardControllerTest`; verify default and explicit inclusive date bounds, model projections, and urgent payload's ID/customer/product/quantity/date keys.
- **Tenant isolation:** Verify repository projection invocation uses authenticated Company ID, and the batch query receives only order IDs from the projection results. No user-supplied tenant identifier is accepted.
- **Database/migration/PDF/export/email:** No migration or such workflows apply.

### Execution checklist and results
- [x] Focused repository, `DashboardControllerTest`, and `OrderServiceTest` executed.
- [x] Generated H2 SQL reviewed; production PostgreSQL SQL and transfer not measured.
- [x] Run `git diff --check`.

| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| Phase 3.2 focused suite | Pass | Codex / 2026-12-02 | 31 tests, 0 failures/errors |
| H2 generated SQL shape | Pass | Codex / 2026-12-02 | Order selects ten order/client values; item batch selects order ID, product name, quantity and orders by item ID |
| Runtime SQL / Neon transfer | Not run | Codex / 2026-12-02 | Runtime SQL/transfer not yet captured |

**Overall status:** Pass for focused automated validation; production SQL and transfer were not measured.

## Order item price create/edit regression

### Scenarios
- Select a product with a base price of ₹10.00 and GST 5%, quantity 1. Confirm the form calculates ₹10.50 (₹0.50 tax at 5%), submits `itemPreGstUnitPrices`, and the saved total remains ₹10.50 in the order list and edit form.
- Save and reopen an item with a legacy inclusive unit price and no stored pre-GST price. Confirm its base price is derived using that product's GST rate, not a hard-coded 18%.
- Repeat with a zero or missing GST rate and confirm the legacy unit price is not taxed again.

**Automated scenarios added:** `OrderControllerTest`, `OrderServiceTest`, and `OrderFormTemplateTest` now cover 5% GST create totals, submitted edit price, legacy edit reconstruction, zero/missing GST, forged foreign-Company Product IDs, and changed Product GST behavior.

**Execution (2026-12-05):** The exact requested Maven command could not create its default `C:\.m2\repository`. Focused tests passed when retried with `-Dmaven.repo.local=C:\Users\mishr\.m2\repository`: 53 tests, 0 failures, 0 errors, 0 skipped. Maven emitted a non-fatal 401 while checking Flyway metadata; compilation and tests completed successfully.

**Behavior/limitation:** OrderItem has no historical GST percentage snapshot. For legacy rows without a stored pre-GST price, the form reconstructs from the current Product GST rate; a rate changed since the order therefore changes the displayed reconstructed base price. Zero or missing GST treats the legacy inclusive unit price as the base price.
