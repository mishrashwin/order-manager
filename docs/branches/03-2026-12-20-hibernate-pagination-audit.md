# Branch: Hibernate Orders pagination audit

## Branch and objective
- **Branch name:** `pagination-audit`
- **Feature / development objective:** Verify Orders pagination, its batch item summaries, tenant boundaries, SQL shape, historical Hibernate warnings, and current regression coverage.
- **Status / dates:** In progress; started 2026-12-20.

## Problem statement
At audit start, `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields` stubbed the legacy paged repository method, while the active service invoked `findOrdersByCompanyAndDateRange`; the test failed with a null page. Historical Playwright notes also reported 11 `HHH90003004` warnings against earlier paged collection-fetch methods, so current declarations and runtime behavior required verification.

## Scope
- **Included:** Audit the active Orders list paths and every `orderItems` EntityGraph; correct the stale service test; verify paging, sorting, tenant filtering, batch item retrieval, query counts, SQL, and reproducible Hibernate warnings; make only evidence-backed changes.
- **Excluded:** Changes to financial/business workflows, dashboard behavior, Vendor PO behavior, migrations, caching, and unrelated local work.

## Features implemented
- [x] Corrected the service test to stub and verify the active date-range repository path, current-page IDs, summary grouping, fallback, and empty-page behavior.
- [x] Added H2 repository integration coverage for all four active list filters, both tenants, SQL pagination, summary batching, sorting, and page boundaries.
- [x] Removed the collection fetch from the retained legacy paged date-range method. The method remains available and is guarded by `hibernate.query.fail_on_pagination_over_collection_fetch=true` in its integration test.
- [x] Corrected stale controller template assertions to the current Created On markup.

## Technical implementation summary
Initial source inspection shows `OrderController.listOrders` calls `OrderService.searchOrderList`. That method selects one of four page repository methods and then calls `findDashboardItemsByOrderIds` once with IDs from the returned page. All four active page methods include the tenant company predicate and use EntityGraphs limited to `company` and `client`; no active page query currently declares `orderItems` in an EntityGraph. The historical warning report names older repository methods and does not establish current runtime behavior.

## Database and entity changes
None planned. `Order.orderItems` is lazy and annotated with `@BatchSize(size = 25)`; the Orders list computes its display summary from a DTO projection instead of traversing that collection.

## API, controller, and service changes
No endpoint or pagination contract change planned. The existing two-step path should remain unless SQL or test evidence demonstrates a defect.

## UI, template, and static asset changes
None planned.

## Business rules and validations
Preserve inclusive business `orderDate` ranges and stable sorting by `createdAt DESC NULLS LAST, id DESC`. Search and date predicates must be applied before pagination.

## Security and tenant isolation
All active Orders page queries must constrain `company.id`; summary batching must receive IDs from that tenant-scoped current page only. Verify with at least two companies.

## Configuration changes
No production Hibernate configuration change planned. SQL output or Hibernate statistics, if used, will be test-scoped.

## Migration details
None.

## Dependencies and prerequisites
Existing Maven workspace cache and project test infrastructure. PostgreSQL/Playwright E2E availability will be checked and recorded.

## Known limitations
- Initial focused baseline: 59 tests, with one OrderService test error and one OrderController template assertion failure; the Dashboard projection repository tests passed 3/3.
- Existing local changes at start: `src/main/resources/application-dev.properties`, `src/test/resources/application-e2e.properties`, and untracked `order-manager_2026-12-20.zip`. These are outside scope.
- Windows system-wide process inspection is restricted in this sandbox; prior Java/Maven processes were not visible to the available process listing.
- Initial Playwright attempts appeared stalled during slow Spring context and fixture initialization. A subsequent run completed; both Orders E2E scenarios passed and no `HHH90003004` warning was found in fresh logs.

## Future enhancements
Only follow up on remaining warnings or query inefficiencies demonstrated by test or E2E evidence.

## Related commits and PRs
Starting HEAD: `47e88fdfdaf3499ffde079dcff310f260bb3405f`.

## Documentation updates
- [x] README applicability reviewed; no capability, setup, or user workflow change applies.
- [x] Backend pagination guidance and test-case index updated. Historical Playwright warning is explicitly treated as historical; current PostgreSQL runtime was checked on 2026-12-20.
- [x] Paired testing guide: [03-2026-12-20-hibernate-pagination-audit-TESTING.md](03-2026-12-20-hibernate-pagination-audit-TESTING.md)

## Repository method / EntityGraph audit
| Repository method | Graph | Callers / usage | Pagination | Risk and recommendation |
|---|---|---|---|---|
| `findAllByCompanyIdOrderByCreatedAt(Long, Pageable)` | company, client | `searchOrderList`; active unfiltered list | Yes | No collection fetch; keep. |
| `searchOrdersWithoutDate(...)` | company, client | `searchOrderList`; active search-only list | Yes | No collection fetch; keep. |
| `findOrdersByCompanyAndDateRange(...)` | company, client | `searchOrderList`; active date-only list | Yes | No collection fetch; keep. |
| `searchOrdersByDate(...)` | company, client | `searchOrderList`; active combined list | Yes | No collection fetch; keep. |
| `findByCompanyId(Long)` | company, client, orderItems, product | No source callers found | No | Not a pagination defect here; retain unused legacy method pending separate cleanup evidence. |
| `findByCompanyId(Long, Pageable)` | no collection graph | Only legacy `getOrdersByCompanyId`; service has no production caller | Yes | Safe from collection-fetch pagination; retain. |
| `searchOrders(...)` | no collection graph | No source callers found | Yes | Historical implementation differs; safe as declared; retain. |
| `findByCompanyIdAndOrderDateBetween(..., Pageable)` | company, client | No active caller after test correction | Yes | Collection graph removed; retained and exercised under fail-on-pagination guard. |
| `findByCompanyIdAndOrderDateBetween(...)` | company, client, orderItems, product | Legacy `getOrdersByCompanyIdAndDateRange`; service has no production caller | No | Non-paginated list; no pagination risk. Retain. |
| `findByIdAndCompanyId(...)`, `findDetailedById(...)` | company/client and orderItems/product | Single-order service lookup callers | No | Single result, not paginated; keep. |
| `findByCompanyAndDateRangeAndClientId(...)`, `findByCompanyAndDateRangeAndNoClient(...)` | company/client and orderItems/product | Statistics drill-down service/controller callers | No | Non-paginated lists; not collection-fetch pagination. Keep. |

## Decisions and outcomes
- **Decision:** Audit and instrument the current query path before changing repository behavior.
- **Outcome:** H2 guarded repository, focused, full-suite, and two PostgreSQL-backed Orders Playwright tests pass. Fresh SQL/query logs contain no `HHH90003004`; no source method generated the warning in this run. P2 verification is complete for the requested Orders runtime scenarios.
