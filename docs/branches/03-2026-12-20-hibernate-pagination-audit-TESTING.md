# Branch Testing Guide: Hibernate Orders pagination audit

## Feature overview and testing objective
Verify that the Orders list applies tenant, search, and date filters in database-paginated queries, sorts deterministically, and loads item summaries only for returned page IDs without per-order item queries or in-memory collection pagination.

## Preconditions and test environment
- **Application/build:** `pagination-audit`, starting HEAD `47e88fdfdaf3499ffde079dcff310f260bb3405f`; Java 17/Maven 3.10.
- **Environment/profile:** H2 in PostgreSQL mode for repository integration tests; PostgreSQL plus Playwright for the Core Modules E2E if available.
- **Services/configuration:** Existing Maven cache in `target/maven-repository`; no application dependency or production logging change planned.
- **Preconditions:** Preserve pre-existing modifications to `application-dev.properties`, `application-e2e.properties`, and untracked ZIP.

## Required test data
At least two Companies with overlapping date ranges and distinguishable orders, search terms, item rows, equal creation timestamps, and at least one legacy null timestamp. Include zero-item and multi-item orders and enough rows to cross multiple page boundaries.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| Company A USER | Authenticated tenant access | Verify Company A list/search/date and item boundaries |
| Company B USER | Authenticated tenant access | Verify reciprocal tenant boundaries |

## Test scenarios

### Positive test cases
#### PAG-01 — Four Orders list filter paths
Exercise unfiltered, search-only, date-only, and combined search/date listing queries for both companies.

**Expected result:** Each result is paginated and deterministically sorted; predicates and count remain Company-scoped; no other tenant's order is returned.

#### PAG-02 — Two-step page item summaries
Fetch a page containing zero-item, one-item, and multi-item orders, then call the batch projection with the page IDs.

**Expected result:** One summary query returns only those page IDs; DTO summaries group every item in deterministic item-ID order and legacy product/quantity fallback remains intact.

#### PAG-03 — SQL pagination and query count
Capture SQL or test-scoped Hibernate statistics while fetching a full page and its item summaries.

**Expected result:** Database SQL applies page limit/offset (H2 equivalent is acceptable); observed work is one order page query, a count query when required, and one batch summary query, with no query per order.

#### PAG-04 — Page and sort boundaries
Check empty, one row, exactly one page, multiple pages, first/middle/last/beyond-last page, timestamp ties, null timestamps, and page continuity.

**Expected result:** No duplicate or missing rows across valid page boundaries; ordering is creation time descending, nulls last, then ID descending.

### Negative validation scenarios
#### PAG-05 — Empty search/date matches
Search for a nonexistent term and choose a valid date range with no matching order.

**Expected result:** Empty page is returned; item-summary repository is not called.

#### PAG-06 — Cross-tenant filters and item IDs
Search using the other tenant's unique term and date range; inspect the page IDs passed to item batching.

**Expected result:** No foreign order or item is returned, even when the other company matches the same search/date predicates.

### Authorization and tenant-isolation tests
Verify USER requests derive Company from authenticated context and cannot select another Company via URL/query input. Repository tests cover both tenants on all four list paths and the batch query.

### Regression tests
- [x] `OrderServiceTest` current repository stub and complete page-to-summary mapping.
- [x] `OrderControllerTest` pagination/filter model and existing template behavior.
- [x] Order repository SQL/tenant/boundary integration tests.
- [x] Historical `HHH90003004` warning reproduction checks.
- [x] Core Modules Playwright Orders read-only scenarios.

### Database and migration verification
No migration is planned. Use H2 SQL evidence and the E2E database only if its safety guard and environment are available.

### PDF, export, and email checks
Not applicable; no such behavior is in scope.

## Defect recording guidance
Record scenario, command, Java/Maven/Hibernate versions, exact SQL or warning code, tenant fixture, page IDs and counts, expected and actual results, and sanitized evidence.

## Test execution checklist
- [x] Baseline and focused test results recorded.
- [x] All four active query paths and paging boundaries verified.
- [x] SQL page limit/offset and summary batching verified.
- [x] Tenant isolation verified for two companies.
- [x] Legacy collection-fetch methods and callers audited.
- [x] Playwright E2E attempted; blocker recorded.
- [x] Full regression suite result recorded.
- [x] `git diff --check` passed.

## Test results
| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| Baseline `OrderServiceTest`, `OrderControllerTest`, `DashboardOrderProjectionRepositoryTest` | Fail | Codex / 2026-12-20 | 59 tests: stale service stub errors; stale Created On template assertion fails; projection repository tests pass 3/3. |
| Focused suite: service, controller, list repository, dashboard projection | Pass | Codex / 2026-12-20 | 63 tests passed, 0 failures/errors/skips. |
| PAG-01 to PAG-06 | Pass | Codex / 2026-12-20 | H2 PostgreSQL mode, two companies, four filters, current-page IDs, summary grouping, SQL page clauses, deterministic boundaries. Strict collection-fetch pagination guard enabled. |
| Full Maven suite | Pass | Codex / 2026-12-20 | 460 tests, 0 failures, 0 errors, 4 skipped. Offline workspace Maven cache; formatter skipped only. |
| Playwright Orders E2E / PostgreSQL warning reproduction | Pass | Codex / 2026-12-20 | Two Orders scenarios passed (2 tests, 0 failures/errors/skips). SQL/query log: `target/p2-postgres-orders-e2e-final.log`; fresh Failsafe XML/text report under `target/failsafe-reports`. Zero `HHH90003004` matches. |
| `git diff --check` | Pass | Codex / 2026-12-20 | No whitespace errors. |

**Overall status:** Completed. Unit/repository/full-suite and PostgreSQL-backed Orders runtime verification passed.

**Blockers or notes:** The first observed delay was slow Spring context/fixture startup (about 40–75 seconds); PostgreSQL connections were established and the browser tests then completed. Historical Surefire/Failsafe reports were not used as evidence. Fresh logs show page SQL with database offset/limit and a single item-summary `IN` query over current-page IDs; no `HHH90003004` warning was emitted.
