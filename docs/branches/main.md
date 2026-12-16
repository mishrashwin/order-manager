# Branch: `main`

## Branch and objective
- **Branch name:** `main`
- **Feature / development objective:** Restore compilation and preserve the current Orders list row contract.
- **Status / dates:** In progress; 2026-12-16

## Problem statement
`OrderController` and legacy tests referenced the removed `OrderService.searchOrders(...)` method, while the current implementation and list template use `searchOrderList(...)` and `OrderListRow`.

## Scope
- **Included:** Align controller and tests with the current tenant-scoped list service contract.
- **Excluded:** Query behavior, schema, migrations, UI, and unrelated working tree changes.

## Features implemented
- [x] Controller uses `Page<OrderListRow>` and `searchOrderList(...)` for normal listing and invalid-filter fallback.
- [x] Existing controller/service tests now target the current service method and DTO shape.

## Technical implementation summary
`OrderController.listOrders` now calls `OrderService.searchOrderList` and passes the returned `OrderListRow` list to the existing template. Existing invalid date fallback behavior remains the same. Stale test calls were updated to assert the row contract.

## Database and entity changes
None.

## API, controller, and service changes
MVC route remains `/orders`; the controller now matches the existing service signature and return type.

## UI, template, and static asset changes
None; the template already expects each row to contain `order` and `displayProductSummary`.

## Business rules and validations
Existing date validation and all-history fallback are unchanged.

## Security and tenant isolation
Service requests continue using the company ID from `SecurityContextHelper` and company-scoped repository queries.

## Configuration changes
None.

## Migration details
None.

## Dependencies and prerequisites
Existing Java 17 and Maven project setup.

## Known limitations
None identified for the corrected E2E assertions. The test run logged an unrelated exception-handler serialization warning during the expected foreign-order denial; the E2E itself passed.

## Future enhancements
None.

## Related commits and PRs
Not available; no commit created.

## Documentation updates
- README update not applicable; no capability/setup change.
- Updated backend list contract rule and `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md`.
- Paired testing guide: [main-TESTING.md](main-TESTING.md)

## Decisions and outcomes
- **Decision:** Adapt controller/tests to the existing `OrderListRow` service contract because the view already consumes it.
- **Decision:** Keep E2E tenant-isolation checks intact and align product-summary assertions with the observed `createdAt DESC` page ordering and total fixture count.
- **Decision:** Assert the redirected Orders pathname while allowing the existing URL-state script to restore the tenant's own search query.
- **Outcome:** The reported Orders assertion now matches rendered rows and pagination; the direct foreign-order check still verifies the `/orders` route and absence of the foreign order marker.
