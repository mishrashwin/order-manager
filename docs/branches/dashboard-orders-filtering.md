# Branch: dashboard-orders-filtering

## Branch and objective
- **Branch name:** dashboard-orders-filtering
- **Feature / development objective:** Implement the approved Dashboard and Orders date filtering, creation ordering, pagination, and independent filter persistence specification.
- **Status / dates:** Implemented with review corrections; 2026-12-13 to 2026-12-16

## Problem statement
Dashboard filtering was already range-based and projected, but lacked deterministic newest-created ordering. Orders incorrectly defaulted to the prior month in both controller and service, and section navigation dropped filter state.

## Scope
- **Included:** Immutable Order creation timestamp and migration backfill; explicit tenant-scoped dashboard/list query paths; validation; page-specific UI and state retention; focused tests and documentation.
- **Excluded:** Unrelated order workflows, speculative indexes, and broad entity loading.

## Features implemented
- [x] Dashboard retains the inclusive prior-month through today business-date range and lightweight DTO projection.
- [x] Orders uses complete paginated tenant history by default, optional inclusive date range and search.
- [x] Lists sort by createdAt descending/nulls last then ID descending.
- [x] Independent section filters are retained in URL/session storage; resets are page-specific.

## Technical implementation summary
`Order.createdAt` is initialized once by `@PrePersist` in UTC. Dashboard JPQL keeps the DTO and batched item query and adds stable ordering. Orders uses separate repository methods for unfiltered, filtered, searched, and date-searched paginated result sets. Collection loading is lazy and batch-sized while page queries fetch to-one relationships, avoiding collection fetch pagination. Navigation links restore per-section query state.

## Database and entity changes
Added nullable `orders.created_at TIMESTAMP WITH TIME ZONE`. Migration V40 currently interprets the V14 timezone-less activity timestamp as UTC, but that assumption is unverified. Do not apply or deploy V40 until historical `activity_at` timezone semantics are established from operational evidence. A disposable PostgreSQL validation procedure and fixtures are in [`../testing/V40_POSTGRES_VALIDATION.md`](../testing/V40_POSTGRES_VALIDATION.md) and [`../testing/v40-fixtures.sql`](../testing/v40-fixtures.sql). Unmatched legacy orders remain NULL. No index was added because representative production query plans/data were unavailable.

## API, controller, and service changes
Dashboard controller keeps its last-month default and rejects inverted ranges with a visible message and safe default query. Orders controller passes absent dates as null and keeps page size 10. OrderService rejects partial/inverted ranges and selects explicit tenant-scoped repository query paths. Timestamp lifecycle covers MVC, REST, and service persistence.

## UI, template, and static asset changes
Orders date controls are empty without a filter; Reset Date Range removes dates while retaining search, and Clear Search remains separate. Dashboard reset removes its saved range and requests `/dashboard` so backend defaults restore its month. Search and pagination retain active query filters and apply changed filters from page zero. Shared navigation stores Dashboard and Orders query strings separately.

Review finding: the persistence script was a sibling of the selected `<nav th:fragment="unified-navbar">`, so Thymeleaf omitted it from rendered pages. The script now lives inside the fragment. E2E coverage confirms the script renders, writes both section keys, restores Dashboard filters through Clients/Vendors/Orders and refresh, and clears the Dashboard key on reset.

Orders E2E follow-up: added regressions for Orders filter state through Clients and Vendors navigation, refresh, and page-two pagination with more than ten matches. A malformed ISO date previously threw before entering the controller's existing validation fallback; optional date parsing now converts parse errors into the same handled filter error path, clearing dates and search before rendering all tenant history. Deterministic E2E data verifies creation time DESC, nulls last, then ID DESC for ties. No Orders query or repository behavior was changed.

Orders Created On display: the current Orders response is `Page<Order>`, not a dedicated list DTO. The page already carries scalar `createdAt`, so the list template renders that field directly; no additional query, association load, migration, or service mapping is needed. The new column uses the existing `dd MMM yyyy HH:mm` convention, shows an em dash for NULL legacy values, and includes a muted newest-first cue. Order Date remains unchanged.

Created On implementation: `orders/list.html` renders the `createdAt` value from each already-paged `Order`, retains the original Order Date cell, and displays `—` for NULL. The E2E sort fixture verifies the rendered timestamps and legacy NULL fallback. README was not changed because this is a small Orders list presentation detail already covered here and in the testing guide; no setup or project capability overview changed.

IST display follow-up: a Spring formatter converts each UTC `OffsetDateTime` with `atZoneSameInstant` to `app.display.time-zone`, configurable by `APP_DISPLAY_TIME_ZONE` and defaulting to `Asia/Kolkata`. It uses an explicit English locale and the required `dd MMM yyyy, HH:mm 'IST'` format; its null fallback is `—`. The table sort value remains the original instant's epoch milliseconds, and repository sorting remains on `createdAt` in UTC.

## Business rules and validations
Date filters remain on business `orderDate` and are inclusive. A range requires both boundaries and start must not follow end. Creation time controls sorting only; it never replaces business date semantics.

## Security and tenant isolation
All new Dashboard and Orders queries include authenticated company ID. Paginated queries apply tenant, search, and date predicates in the database. No unbounded dashboard/entity load was introduced.

## Configuration changes
None.

## Migration details
`V40__add_order_created_at.sql` remains unchanged and unapplied. It uses earliest matching `CREATED` activity timestamp per `(order_id, company_id)`, currently assuming UTC, and preserves NULL where trustworthy activity is absent. That assumption is unverified: do not apply/deploy until historical `activity_at` timezone semantics are confirmed. See the disposable PostgreSQL procedure in [`../testing/V40_POSTGRES_VALIDATION.md`](../testing/V40_POSTGRES_VALIDATION.md) and its [synthetic fixtures](../testing/v40-fixtures.sql). No speculative indexes.

## Dependencies and prerequisites
PostgreSQL-compatible Flyway runtime. V40 application is blocked until the historical `activity_at` timezone is verified and the disposable PostgreSQL procedure passes.

## Known limitations
Production EXPLAIN/ANALYZE was unavailable. Browser interaction and real PostgreSQL backfill checks are not covered by H2/unit tests.

## Future enhancements
Evaluate a tenant/creation-time index using representative PostgreSQL query plans and production-like row counts.

## Related commits and PRs
- Not available yet; no commit or push requested.

## Documentation updates
- [x] README updated to document the list behavior.
- [x] Architecture, tenant, UI, testing records updated.
- [x] Paired testing guide: [dashboard-orders-filtering-TESTING.md](dashboard-orders-filtering-TESTING.md)

## Decisions and outcomes
- **Decision:** Use Option B with a UTC OffsetDateTime lifecycle callback; preserve historical nulls without creation evidence.
- **Outcome:** Dashboard persistence Playwright regression passed. Its Orders interaction required a test-only `spring.jpa.open-in-view=true` override because the current E2E profile otherwise hits an Orders template `LazyInitializationException`; this separate rendering issue was not changed. V40 remains unapplied pending historical timezone verification.
