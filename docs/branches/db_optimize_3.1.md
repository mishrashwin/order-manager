# Branch: `db_optimize_3.1`

## Branch and objective
- **Branch name:** `db_optimize_3.1` (the checked-out branch; continues the existing `db_optimize` work record)
- **Objective:** Secure Order create/edit Product binding and preserve pre-GST price behavior without schema changes.
- **Status:** Implementation complete; focused tests passed on 2026-12-05 using the existing user Maven cache.

## Problem and scope
Order form Product IDs were resolved globally. This allowed forged cross-Company IDs to attach a foreign Product to a tenant order. Edit reconstruction also depends on live Product GST when legacy OrderItem has no stored pre-GST price.

Included: Company-scoped Product lookup, rejection of missing/foreign Products, base-price preservation, inclusive totals, legacy form reconstruction, focused tests, and engineering/test documentation. Excluded: migrations, schema changes, unrelated audit, tenant, date, or status behavior.

## Implementation
- `ProductService.getProductByIdAndCompanyId` delegates to the existing `findByIdAndCompany_Id` repository query.
- Order create/update resolve submitted Product IDs using authenticated Company ID and reject unresolved IDs.
- `OrderItem.getEditablePreGstUnitPrice` reconstructs legacy base prices from inclusive unit price and current Product GST; line total display falls back to legacy unit price.
- Submitted pre-GST values remain the line base price; OrderService retains GST-inclusive total calculation.

## Impact and limitations
- Database/entities: no schema or mapping changes.
- API/controller/service: MVC only; existing order audit, tenant assignment, dates, and status flow are preserved.
- UI: Order form legacy edit values and total fallback corrected.
- Security: Product selection is Company-scoped from the authenticated context.
- Configuration/dependencies/migrations: none.
- Limitation: OrderItem does not snapshot historical GST percentage. A changed current Product rate changes legacy reconstruction and may change totals on resave.
- README update: not applicable; internal security and calculation correction does not change setup or user capability.

## Documentation and outcome
- Updated backend, tenant, and testing rules, controller/service test matrix, test progress, and paired testing guide.
- No commit or PR; explicitly not requested.
- Outcome: 53 focused tests passed with 0 failures, 0 errors, and 0 skipped. The default Maven repository path is unwritable; see [`db_optimize_3.1-TESTING.md`](db_optimize_3.1-TESTING.md) for the successful cache override.
