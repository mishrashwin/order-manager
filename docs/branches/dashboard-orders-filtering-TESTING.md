# Branch Testing Guide: dashboard-orders-filtering

## Feature overview and testing objective
Verify Dashboard range defaults and projection behavior; verify Orders paginated all-history default, optional date/search filters, stable ordering, and independent navigation state.

## Preconditions and test environment
- **Application/build:** Current branch; run `mvn test -Dtest=OrderControllerTest,OrderServiceTest,DashboardControllerTest,DashboardOrderProjectionRepositoryTest`.
- **Environment/profile:** Unit tests and H2 PostgreSQL mode repository tests; PostgreSQL migration validation should use a disposable PostgreSQL database.
- **Services/configuration:** Flyway migrations enabled in application environments.
- **Preconditions:** Tenant users from two companies and orders with known, tied, null, boundary, and out-of-range creation/business dates.

## Required test data
At least two tenant companies; one company with dates at both inclusive boundaries and orders sharing/nulling createdAt; second company with similarly searchable orders; legacy activity rows including duplicates, foreign-company activity, and missing CREATED activity.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| Tenant ADMIN | Dashboard and order list | Validate filters, pagination, reset, and search |
| Tenant USER | Existing list permissions | Confirm existing access behavior |

## Test scenarios

### Positive test cases

#### DASH-01 — Default and selected date range
1. Open Dashboard without query parameters, then select a custom inclusive range.
2. Refresh and navigate to Orders and back.

**Expected result:** Dashboard defaults to past month through today, custom URL range remains visible, and its DTO list/urgent notices use that range.

#### ORD-01 — All history pagination and search
1. Open Orders without date parameters with more than ten company orders.
2. Page forward and search both without dates and with an inclusive date range.

**Expected result:** All tenant history is available through 10-row database pages; ordering is createdAt descending/nulls last then ID descending; filters persist in page URLs.

#### ORD-02 - Orders filter state and filtered pagination
1. Apply a custom date range and search term that matches more than ten tenant orders.
2. Navigate Orders -> Clients -> Orders and Orders -> Vendors -> Orders; refresh Orders while filters are active.
3. Open page two of the filtered results.

**Expected result:** URL parameters, date inputs, search input, and matching results remain consistent after each navigation and refresh. Page two retains date/search parameters and contains only matching tenant orders.

#### ORD-03 - Creation ordering and malformed dates
1. Seed orders with known `created_at` timestamps, equal timestamps, and NULL timestamps; open the list narrowed to those orders.
2. Request `/orders` with a malformed date parameter plus a search term.

**Expected result:** Rows sort by `createdAt DESC`, NULLS LAST, `id DESC`. Malformed input returns the Orders list with a validation message, cleared date/search controls, and the all-history tenant query.

#### ORD-04 - Created On display
1. Open Orders containing rows with known non-NULL UTC creation timestamps and at least one legacy NULL timestamp.
2. Compare the Created On values with the stored instants and the Order Date values.

**Expected result:** Created On displays `dd MMM yyyy, HH:mm IST` converted from UTC, NULL values display `—`, the Order Date column is unchanged, and the Created On header indicates newest-first ordering.

For IST display verification, configure `app.display.time-zone` (or `APP_DISPLAY_TIME_ZONE`) and use UTC fixture instants. The default is `Asia/Kolkata`; expected output uses `dd MMM yyyy, HH:mm IST`. Include a UTC instant that rolls into the next local calendar date and confirm the row order still follows the original UTC instants and tie-breaker.

#### STATE-01 — Independent state and reset
1. Set a custom Dashboard range, navigate Dashboard → Clients → Dashboard and Dashboard → Vendors → Dashboard, then refresh.
2. Set a distinct Orders date/search state, navigate to Dashboard and back to Orders, then reset Dashboard.

**Expected result:** Each page restores only its own state. Dashboard reset clears its saved range and requests the backend default. Orders Reset Date Range clears dates but retains search; Clear Search remains separate.

#### E2E-STATE-01 — Playwright URL and storage verification
Run the focused Playwright test below. It checks rendered navbar script presence, query URLs, `orders-dashboard-filters` and `orders-list-filters`, date controls, displayed order cards, refresh, cross-section independence, and Dashboard reset.

```powershell
mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#dashboardCustomRange_survivesClientsVendorsRefreshAndIndependentOrdersFilters' '-Dspring.jpa.open-in-view=true' '-Dformatter.skip=true' verify
```

The test-only `spring.jpa.open-in-view=true` override is needed because the current E2E profile's `open-in-view=false` causes `/orders` rendering to throw a lazy collection initialization exception. This override is limited to the test invocation; production settings are not changed by this check.

The focused Orders E2E command covers ORD-02 and ORD-03:

```powershell
mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination+ordersCreationOrderingAndMalformedDates_areStableAndHandled' '-Dspring.jpa.open-in-view=true' '-Dformatter.skip=true' verify
```

### Negative validation scenarios

#### DATE-01 — Invalid range
1. Submit a one-sided Orders range and an inverted Dashboard or Orders range.

**Expected result:** Clear validation feedback; no implicit month is substituted for a partial Orders range.

### Authorization and tenant-isolation tests

#### TENANT-01 — Company boundary
1. Search and paginate as tenant A when tenant B has matching records.

**Expected result:** No tenant B order appears; predicates are applied before pagination.

### Regression tests
- [ ] Dashboard DTO projection and one batched item query remain in use.
- [ ] Existing dashboard urgent notification behavior remains range-scoped.
- [ ] Orders page size remains ten and standard list actions remain available.

### Database and migration verification
- [ ] Follow [`V40 PostgreSQL validation`](../testing/V40_POSTGRES_VALIDATION.md), including the required historical `activity_at` timezone evidence check before applying V40 to disposable PostgreSQL.
- [ ] Confirm new persistence assigns created_at and updates preserve it.

### PDF, export, and email checks
- Not applicable.

## Defect recording guidance
Record scenario ID, environment/build, role and tenant, exact steps, expected and actual result, evidence with sensitive data removed, severity, and reproducibility.

## Test execution checklist
- [ ] Preconditions and test data prepared.
- [ ] Positive scenarios executed.
- [ ] Negative validation scenarios executed.
- [ ] Authorization and tenant-isolation scenarios executed.
- [ ] Regression scenarios executed.
- [ ] Migration check executed.
- [ ] Results below match actual execution.

## Test results

| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| Previous focused automated tests | Pass | Codex / 2026-12-13 | 59 passed, 0 failed/errors/skipped; superseded by review-fix suite |
| Review-fix focused automated tests | Pass | Codex / 2026-12-15 | 61 passed, 0 failed/errors/skipped; exact command recorded below |
| PostgreSQL migration/backfill | Blocked | Codex / 2026-12-15 | Historical `activity_at` timezone is unverified; see validation procedure |
| Dashboard/Orders persistence Playwright regression | Pass | Codex / 2026-12-16 | 1 passed, 0 failures/errors; command and profile override documented above |
| Orders navigation, refresh, filtered pagination, ordering, malformed-date Playwright regressions | Pass | Codex / 2026-12-16 | 2 passed, 0 failures/errors/skips; focused command above |
| OrderController focused unit tests | Pass | Codex / 2026-12-16 | 23 passed, 0 failures/errors/skips; `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o '-Dtest=OrderControllerTest' '-Dformatter.skip=true' test` |
| Orders IST formatter/controller/service tests | Pass | Codex / 2026-12-16 | 58 passed, 0 failures/errors/skips; command recorded in TEST_PROGRESS |
| Orders Created On display Playwright regression | Pass | Codex / 2026-12-16 | 1 passed, 0 failures/errors/skips with `-Duser.timezone=America/New_York`; verifies IST strings, midnight rollover, NULL em dashes, and creation ordering |
| Full CoreModulesReadOnlyE2EIT class attempt | Fail | Codex / 2026-12-16 | Broad run: two older USER/ADMIN module-list row-count assertions failed (expected 10 rows, got 0 and 8), and the new page-two selector was initially ambiguous. The selector was corrected; focused Orders methods pass. |

**Overall status:** Focused unit and Playwright checks pass; V40 PostgreSQL execution is blocked pending timezone evidence.

**Blockers or notes:** Report exact test outcomes after execution; do not infer production migration results from H2.

Execution update (2026-12-13): focused Maven suite passed: `OrderControllerTest` 20/20, `OrderServiceTest` 31/31, `DashboardControllerTest` 5/5, `DashboardOrderProjectionRepositoryTest` 3/3; total 59 passed, 0 failed/errors/skipped. Command: `mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' '-Dformatter.skip=true' '-Dtest=OrderControllerTest,OrderServiceTest,DashboardControllerTest,DashboardOrderProjectionRepositoryTest' test`. PostgreSQL migration and browser navigation checks remain unrun.

Execution update (2026-12-15): review-fix focused Maven suite passed: `OrderControllerTest` 22/22, `OrderServiceTest` 31/31, `DashboardControllerTest` 5/5, `DashboardOrderProjectionRepositoryTest` 3/3; total 61 passed, 0 failed/errors/skipped. Command: `mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' '-Dformatter.skip=true' '-Dtest=OrderControllerTest,OrderServiceTest,DashboardControllerTest,DashboardOrderProjectionRepositoryTest' test`. PostgreSQL execution remains blocked until historical `activity_at` timezone semantics are verified. Browser navigation checks remain unrun.

Execution update (2026-12-16): Playwright regression passed 1/1 with 0 failures/errors/skips using the command in E2E-STATE-01. Before the fragment fix it reproduced the reset: storage was null and Dashboard returned with the default range after Clients and Vendors. The script was omitted because it was outside the selected navbar fragment. The focused test used `-Dspring.jpa.open-in-view=true` only to bypass the current E2E profile's separate Orders lazy-initialization failure; without that test override, `/orders` returns a template 500 before the independence checks run. No E2E or production properties were changed.
