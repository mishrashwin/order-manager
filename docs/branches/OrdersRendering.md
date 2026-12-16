# Branch: `OrdersRendering`

## Branch and objective
- **Branch name:** OrdersRendering
- **Feature / development objective:** Fix Orders list rendering when production disables Open EntityManager in View.
- **Status / dates:** In progress; 2026-12-16

## Problem statement
The list template called an entity getter that traversed lazy order items after the service persistence context closed, causing a template failure.

## Scope
- **Included:** Batched page item projection, transaction-built list display rows, template update, service/controller/E2E regression coverage.
- **Excluded:** Dashboard, schema, migration, and persisted data changes.

## Features implemented
- [x] Orders list receives a precomputed product summary while retaining legacy product/quantity fallback.

## Technical implementation summary
`OrderService.searchOrderList` retains the tenant-scoped paginated order queries and loads item name/quantity projections for just the selected page IDs in one query. It maps results to `OrderListRow` inside a read-only transaction. Paginated repository entity graphs no longer include the item collection. The view reads the DTO summary.

## Database and entity changes
None. No migration or data changes.

## API, controller, and service changes
The Orders controller passes `OrderListRow` values instead of raw entities to the list view; URL and query behavior are unchanged.

## UI, template, and static asset changes
`orders/list.html` reads the precomputed row summary. No styling changes.

## Business rules and validations
Item names and quantities render in order; missing item rows use existing productName/quantity fallback.

## Security and tenant isolation
Existing company-scoped page query is unchanged; item projection is bounded by IDs from that returned page.

## Configuration changes
None. E2E profile keeps `spring.jpa.open-in-view=false`.

## Migration details
None; V40 and all database data remain unchanged.

## Dependencies and prerequisites
Existing Spring Data JPA projection and E2E PostgreSQL/Playwright setup.

## Known limitations
E2E execution depends on the configured dedicated E2E database credentials.

## Future enhancements
None.

## Related commits and PRs
Not available; no commit created.

## Documentation updates
- README update not applicable; no capability/setup change.
- Backend performance and testing rules updated for paginated list summary batching.
- Paired testing guide: [OrdersRendering-TESTING.md](OrdersRendering-TESTING.md)

## Decisions and outcomes
- **Decision:** Do not collection-fetch-join a paginated order query; project item scalars by returned page IDs.
- **Outcome:** Pending focused and E2E test execution.
