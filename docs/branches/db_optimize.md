# Branch: `db_optimize`

## Branch and objective
- **Branch name:** `db_optimize`
- **Feature / development objective:** Reduce database reads and transferred columns on selected workflows; Phase 3.2 narrows dashboard reads to a projection.
- **Status / dates:** In progress; secure tenant-scoped Product binding and price reconstruction update added 2026-12-05. The checked-out Git branch reports `db_optimize_3.1`; this work continues the existing `db_optimize` record.

## Problem statement
Dashboard orders were loaded as full `Order` entities with company/client/item/product associations for card and modal values. This selected more data than the dashboard used and retained graph-loading risk.
Order create/edit forms also submitted pre-GST line prices under a parameter name the controller did not bind, so saved order rows could fall back to stale Product prices and reopen with incorrect calculated values.

## Scope
- **Included:** Dashboard template field audit, dashboard-specific order and item DTO queries, service assembly and urgent notification filtering, focused tests, engineering/test/branch documentation.
- **Additional included fix:** Bind submitted pre-GST order item prices consistently, resolve Product IDs only within the authenticated Company, and use current Product GST when reconstructing legacy edit values.
- **Excluded:** Schema changes, cache, dependencies, other order workflows, entity mapping changes, local properties and ZIP snapshot.

## Features implemented
- [x] Lightweight tenant- and date-scoped dashboard orders with batched item summaries.
- [x] Order create/edit tenant-scoped Product binding, pre-GST price preservation, and rate-aware legacy edit display.

## Technical implementation summary
Use a scalar `DashboardOrderDTO` query for order fields, join only client name, then fetch item names/quantities for all result IDs with one `DashboardOrderItemDTO` query. The service attaches summaries and applies urgent eligibility to this same result. Keep entity-based repository/service methods for other workflows.
Order MVC handlers bind the form's `itemPreGstUnitPrices` parameter and resolve Product IDs through a Company-scoped ProductService method. Foreign or missing Products are rejected. The service total remains GST-inclusive. Legacy edit values are reconstructed from the current Product GST rate, with the legacy inclusive unit price retained for zero/missing rates.

## Database and entity changes
No schema or entity mapping changes. OrderItem does not snapshot historical GST percentage. Legacy edit reconstruction therefore uses the Product's current rate; a changed rate may change reconstructed base price and recalculated total on resave. The dashboard projection selects order ID, client name, legacy product/quantity, total, PO number, status, order/delivery dates, and note. The batch query selects parent order ID, stored product name, and quantity, ordered by item ID for deterministic ascending summary order. Product entity data is not rendered and is not joined.

## API, controller, and service changes
`DashboardController` will use the dashboard projection service method. Existing route, date defaults/bounds, notification shape, and entity workflows remain unchanged.

## UI, template, and static asset changes
None intended; the current dashboard fields and behavior remain the contract.

## Business rules and validations
Preserve inclusive order-date bounds, item/legacy summary formatting, urgent delivery cutoff at today + 7 (with overdue dates included), final-status exclusions, and ascending delivery date sorting.

## Security and tenant isolation
The projection query remains filtered by authenticated tenant Company ID. Item summary query is restricted to IDs returned by that tenant/date query.

## Configuration changes
None. Do not include local `application-dev.properties` changes.

## Migration details
None.

## Dependencies and prerequisites
No new dependencies. Focused Maven tests use repository mocks; runtime SQL verification may use only local analysis database.

## Known limitations
- Runtime SQL and monthly Neon transfer comparison require a representative authenticated request and were not measured unless recorded below.

## Future enhancements
- Measure representative production-period transfer after query changes, without inferring byte reduction from source alone.

## Related commits and PRs
- Starting point: `8d7e1f8` (ancestor of current branch head).
- Commit/PR: Not committed; explicitly deferred.

## Documentation updates
- README update not applicable: internal query optimization does not change capability, usage, or setup.
- Backend performance rules, controller/service test matrix, test progress, paired testing guide, and playbook optimization log are updated for this projection pattern.
- Paired testing guide: [`db_optimize-TESTING.md`](db_optimize-TESTING.md)
- README update not applicable: internal order-price binding correction does not change setup or capability.

## Decisions and outcomes
- **Decision:** Use a single batched item query instead of entity collection fetching or per-order queries.
- **Outcome:** Focused suite passed (31 tests, 0 failures/errors). H2 repository test captured the expected narrow order/item SQL shape and ascending item-ID summary order with IDs inserted out of sequence. Empty item batches use the legacy fallback. Neon transfer was not measured.
- **Order price correction validation:** Focused tests pass on 2026-12-05: 53 tests, 0 failures, 0 errors, 0 skipped using the existing user Maven cache; the default `C:\.m2\repository` location remains unwritable. See paired guide.
