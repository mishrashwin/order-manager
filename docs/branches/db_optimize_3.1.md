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

## Phase 3.3 intent
- Remove the dashboard-only CompanyService lookup/model assignment for `companyName` after verifying the controller advice and shared navbar provide the same value.
- Preserve Company-scoped order/payment operations and authenticated context checks. No schema, migration, configuration, or README changes are planned.
- Update focused dashboard tests, architecture guidance, test matrix/progress, and this branch's paired guide with actual results.

## Phase 3.3 outcome
- Removed the CompanyService dependency and the controller-only company-name query/model assignment. DashboardController still derives Company ID from the authenticated context for tenant order and payment operations.
- `GlobalModelAttributesTest` verifies companyName comes from the authenticated User's Company; focused dashboard tests verify the controller does not override it and the template includes the shared navbar that consumes it.
- Focused tests passed: 6 tests, 0 failures/errors/skips. Source-level evidence: one explicit `CompanyService.getCompanyById` / `CompanyRepository.findById` call removed. Runtime SQL/query count and Neon transfer were not measured.

## Phase 4.2 — Vendor PO duplicate initial load
- **Intent:** Remove duplicate `GET /vendor/pos/list-ajax` on `#vendor-po` navigation while preserving tab switching, list actions, and loading/error UI.
- **Change:** Hash handling now calls `tab.show()` and updates header buttons; the existing `shown.bs.tab` listener is the only initial list-load path. No backend code changed.
- **Test:** Added `VendorListRequestFlowTemplateTest` to assert the hash handler does not call the loader and the tab event still does.
- **Browser verification:** Not run here; procedure and expected counts are in the paired testing guide.
- **README impact:** None; internal request-flow correction only.

## Phase 4.3 — Cache Vendor PO Terms & Conditions settings
- **Intent:** Avoid repeat company settings reads when the Terms & Conditions modal is opened repeatedly during one page visit.
- **Change:** Cache a successful GET result in page memory, share the in-flight request, permit retry after failure, and replace cache data only after successful save. No browser storage or backend changes.
- **Testing:** Added source-level JUnit coverage for cache/retry/save ordering. Manual Network verification procedure is in the paired testing guide.
- **README impact:** None; internal request optimization only.
