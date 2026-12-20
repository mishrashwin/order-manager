## Vendor PO delivery terms entry point removal (2026-11-14)
- Removed the separate Delivery Terms list button and settings page/controller. Delivery terms remain in PO create/edit.
- Automated tests and browser verification: Not run.

## Vendor PO terms editor consolidation (2026-11-14)
- Kept the Vendor Purchase Orders list Terms & Conditions modal as the single visible editor for Company-wide default terms. Removed the duplicate per-PO template selector/editor and the second template management section from PO settings. Delivery-term settings remain separate.
- Automated tests and manual browser/PDF checks: Not run in this session.

## Vendor PO product entry and PDF layout (2026-11-14)
- Replaced unlabeled stacked product inputs with a responsive table containing explicit column headers; create, edit, and JavaScript-added rows use the same structure.
- Retained the separate Price per input used by line calculations while showing only one Unit column in the PDF. Item delivery date is rendered on a new line below the product name.
- Automated tests and manual browser/PDF checks: Not run in this session.

# Test Progress Log

## Session-expiry navbar state (2026-12-19)
- On confirmed heartbeat 401, the shared script now hides only the authenticated greeting and Logout navbar items. It preserves branding/navigation, the current form DOM, and the existing expiration alert/Sign in link; no backend behavior changed.
- Extended `AuthenticationE2EIT.heartbeatUnauthorized_notifiesWithoutDiscardingInputOrRetrying` to assert both navbar items disappear while entered values remain. Playwright authentication E2E passed 13/13; `git diff --check` passed.

## Active-user session reliability review (2026-12-19)
- Focused MockMvc/profile tests: `SecurityConfigCsrfTest` 12/12 and `SessionCookieProfileConfigurationTest` 1/1 passed. Includes invalidated-session 401, no anonymous session creation, preserved login redirect, existing CSRF/logout behavior, role coverage, and profile cookie settings.
- Authentication Playwright E2E: `AuthenticationE2EIT` 13/13 passed via direct Failsafe goals. Added shared-session multi-tab idle/401 behavior, bounded network-error retries, AbortController timeout retries, one-time notification, late 401 suppression after logout initiation, and existing auth/logout checks.
- Temporary Maven settings were used to point at the existing user cache because machine settings target non-writable `C:\.m2`; the temporary file was removed after each run. The previous broad Surefire failure remains documented above and was not rerun in this focused review.

## Active-user session keep-alive (2026-12-19)
- Focused MockMvc/profile command using a temporary Maven settings file with `localRepository=C:/Users/mishr/.m2/repository`: `mvn -s target-maven-settings.xml -Dformatter.skip=true -Dtest=SecurityConfigCsrfTest,SessionCookieProfileConfigurationTest test` — Pass, 12 tests (11 security/CSRF tests and 1 profile settings test).
- Existing Playwright auth E2E invoked directly through Failsafe goals to avoid the Surefire full-suite phase, using the same temporary settings: `mvn -s target-maven-settings.xml -Dformatter.skip=true -Dit.test=AuthenticationE2EIT test-compile failsafe:integration-test failsafe:verify` — Pass, 9 tests, including heartbeat active/idle/resume, 401/form retention, logout, tenant, and OWNER layout checks.
- A separate `verify` attempt ran 454 Surefire tests and failed at two unrelated Order tests: `OrderControllerTest.ordersTemplate_displaysCreatedOnAndNullFallback` and `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields`; Failsafe did not run in that attempt. No claim is made that the complete suite passes.

## Dashboard lightweight DTO projection (2026-12-02)
- Added H2 PostgreSQL-mode repository coverage for tenant/date projection boundaries and item batch projection. Generated SQL shows only projected order/client columns and item order ID/name/quantity, with item rows ordered by ID even when inserted out of order. Item IDs are not selected into the production DTO.
- Added service coverage for one batch call across IDs, no batch call for empty ranges, legacy summary fallback when item rows are empty, paired item summaries, and urgent DTO cutoff/status/order rules; controller tests preserve the model payload contract.
- Focused tests: `mvn "-Dtest=DashboardOrderProjectionRepositoryTest,DashboardControllerTest,OrderServiceTest" test` — Pass, 31 tests, 0 failures/errors.
- H2 SQL shape was runtime verified; actual PostgreSQL/Neon SQL and transfer were not measured.

## Dashboard urgent query elimination (2026-12-02)
- Derived urgent notifications from the existing Company-scoped inclusive order-date range list, eliminating the second Company-scoped urgent-order fetch. Retained the inclusive delivery cutoff (`today + 7`), no lower delivery bound, final-status exclusions, and ascending delivery-date order.
- Focused tests: `mvn "-Dtest=DashboardControllerTest,OrderServiceTest" test` — 26 passed, 0 failures/errors.
- Runtime SQL after-change capture was not performed; local dashboard requests redirect to login without an authenticated tenant session. Expected request SQL removes the former urgent-order select; production/Neon was not accessed.

## Vendor PO number sequence (2026-11-26)
- Replaced count-based numbering with a transaction-bound PostgreSQL atomic counter keyed by Company and current prefix. V39 seeds the highest suffix, including revisions; allocator uses literal prefix matching and validates a numeric suffix.
- Added PostgreSQL coverage for seed values (Company 2/APL=1, 4/LE=13, 6/LIPL=5), existing counters, missing counters, literal prefixes, revision rows, transaction rollback, and 48 concurrent allocations checked against the complete 15–62 range. The test makes 55 allocator calls: 54 committed and 1 rolled back.
- Focused outcomes: PostgreSQL sequence test 1 passed; VendorPoServiceTest 21 passed. Full test compilation is blocked by the duplicate `formatsLargeSnapshotAmountsForPdf()` method at `VendorPdfServiceSnapshotTest.java:97`.

## Vendor PO PDF quantity display (2026-11-23)
- PDF-only display now strips insignificant quantity zeros, so a database-scale value such as `10.000` displays as `10`; any meaningful legacy fractional digits remain visible.
- Reordered the PDF item columns so Qty is immediately followed by Unit. PDF integration coverage checks Indian-grouped whole quantity output without database-scale zeros.
- Test execution: Not run in this session.

## Vendor PO numeric overflow feedback (2026-11-23)
- Vendor PO calculation checks item quantity/pricing unit, monetary item values, GST rates, line values, charges, and PO totals against their database numeric precision before persistence.
- Create/edit MVC handlers convert residual `DataIntegrityViolationException` instances to a safe actionable message instead of exposing PostgreSQL details.
- Added calculation boundary tests and an MVC test for update constraint failure. Test execution: Not run in this session.
- Hardened `GlobalExceptionHandler`: the generic response no longer reflects exception messages or request paths. Residual database errors on PO create/update redirect back to the corresponding form with safe feedback. Handler regression tests added; not run.

## Vendor PO selected Unit persistence (2026-11-23)
- Fixed product resolution overwriting the submitted PO line Unit with Product metadata. Product Unit now fills only a blank PO Unit; the product-change script targets the Unit select control.
- Added service regression coverage for preserving a selected Unit across create and update when Product Unit differs. Test execution: Not run in this session.

## Vendor PO PDF dynamic columns (2026-11-23)
- Added content-based width allocation across HSN, Qty, Unit, Rate, GST, GST Amt, and Amount. Widths total 100%, preserve a minimum Product column, and add separators between each item column.
- Added calculator tests for a long HSN/short Rate and a long Rate/short HSN. Test execution and rendered-PDF visual inspection: Not run in this session.

## Vendor PO PDF headings and value formatting (2026-11-23)
- Changed the row-number heading to `Sr No.` and center-aligned every item header.
- Added Indian digit grouping for quantity values while preserving meaningful fractional digits, and included `%` in each rendered GST percentage.
- Added quantity formatter tests and updated PDF text assertions. Tests and rendered-PDF visual inspection: Not run in this session.

## Vendor PO PDF summary currency symbol (2026-11-23)
- Added `₹` before subtotal, freight, packing, applicable GST summary values, and total.
- Added a PDF text assertion that all six intra-state summary rows carry the symbol. Test execution and rendered-PDF visual inspection: Not run in this session.

## Vendor PO PDF rupee glyph and amount wording (2026-11-23)
- Kept each summary `₹` glyph and formatted amount in one non-wrapping text value and selected a rupee-capable font fallback to avoid the unsupported-glyph `#` rendering.
- Changed amount-in-words prefix to `Indian Rupees`; updated utility and rendered-PDF regression assertions.
- Test execution and rendered-PDF visual inspection: Not run in this session.

## Vendor Bulk Upload Phase 8 (2026-11-01)
- Focused suite `VendorBulkUploadServiceTest`, `VendorControllerTest`, `VendorBulkUploadPreviewTemplateTest`, and `VendorServiceTest`: 41 tests passed, 0 failures/errors.
- `mvn -DskipTests compile`: BUILD SUCCESS.
- Registration tests cover valid-only persistence delegation, per-row failure isolation, row/company context preservation, skips, duplicate row references, result counts, and UI confirmation/results.

## Vendor Registration Results UI (2026-11-01)
- Added bounded vertical scrolling for registration rows and distinct `SKIPPED – INVALID` labels while preserving all row/error fields.
- Focused tests `VendorBulkUploadPreviewTemplateTest` and `VendorControllerTest`: 17 passed; Maven compile passed.

## Vendor Registration Results Layout Correction (2026-11-01)
- Changed the registration table viewport to derive its height from rendered result rows and available space above the fixed footer; the results view collapses validation preview by default and can reopen it.
- Summary uses backend registered, failed, skipped, and total parsed values without double-counting invalid rows.
- The supplied local 14-row workbook parsed successfully in a temporary focused check. Browser verification at 100% and reduced zoom was unavailable because the browser automation host is unavailable.
- `VendorBulkUploadPreviewTemplateTest` and `VendorControllerTest`: 18 passed, 0 failures/errors; `mvn -DskipTests compile`: BUILD SUCCESS.

## Vendor PO Terms & Conditions Modal Fix (2026-10-28)
- Added `VendorPoControllerTest` cases for saving enabled terms, safely defaulting a missing toggle to disabled, and preserving an explicit disabled value; each verifies GET reload persistence.
- Focused save/load controller tests pass (3/3), and `VendorFormTemplateTest` passes (1/1). The full `VendorPoControllerTest` run reports 8 unrelated stale failures (14 tests total).
- `VendorPoServiceTest` reports 10 errors caused by stale repository mock setup; `VendorPdfServiceIntegrationTest` reports 14 context-load errors because `${DATABASE_URL}` is unresolved in the test profile.
- Browser UI inventory did not expose a usable browser tab for interaction or console verification. The modal handlers were moved to the persistent parent page because the PO fragment is inserted through `innerHTML`.

Use this file as the session-to-session handoff log for test implementation.

## Vendor Purchase Order (Vendor PO) Feature Implementation (2026-04-04)
- **Completed full pipeline implementation for Vendor PO feature including:**
  - **PDF Generation**: Added OpenHTMLToPDF dependencies (version 1.0.10) and implemented `VendorPdfServiceImpl.generatePdf()` using Thymeleaf template rendering
  - **Email Enhancement**: Extended `BrevoEmailService` with `sendEmailWithMultipleRecipients()` method supporting multiple TO recipients and CC recipients (company admin auto-CC)
  - **Form UX**: Enhanced `vendor/pos-form.html` with dynamic item row addition, vendor/product dropdowns with tenant-scoped data, and real-time total calculation
  - **Controller Updates**: Added `SecurityContextHelper` integration for tenant isolation in `VendorPoController`
  - **Comprehensive Test Suite**:
    - `VendorPoServiceTest.java` - 15+ test cases covering CRUD operations, business logic, and edge cases
    - `VendorPoControllerTest.java` - MockMvc tests for all endpoints including email sending scenarios
    - `VendorPoRestControllerTest.java` - PATCH endpoint tests with comprehensive validation
    - `VendorPdfServiceIntegrationTest.java` - PDF generation integration tests including concurrent generation
- **Database Migration**: V17__add_vendor_purchase_orders.sql with vendor_purchase_order and vendor_purchase_order_item tables
- **Entities & Services**: Complete entity hierarchy (VendorPo, VendorPoItem, VendorPoStatus) with tenant-aware service implementation
- **Templates**: PDF HTML template (`vendor/pdf/vendor_po.html`) and MVC templates for list/form/view operations
- **Multi-tenant Compliance**: All service methods use `SecurityContextHelper.getCompanyIdFromContext()` for proper tenant isolation
- **Status**: ✅ **COMPLETED** - Full end-to-end Vendor PO feature with PDF generation, email workflow, and comprehensive test coverage

## Accounting-Grade GST Calculation Implementation (2026-04-12)
- **Implemented audit-safe GST calculation system for Vendor POs:**
  - **Entity Update**: Added `gstAmount` field to `VendorPoItem` entity with precision(12, scale=2) for per-item GST storage
  - **Database Migration**: V25__add_gst_amount_to_vendor_po_item.sql adds `gst_amount` column to vendor_purchase_order_item table
  - **Calculation Logic**: Updated `VendorPo.recalcTotal()` to compute per-item GST using formula: `gstAmount = lineTotal × gstPercentage / 100` with HALF_UP rounding
  - **Subtotal Storage**: `VendorPo.totalAmount` now stores subtotal (sum of lineTotals) without GST, maintaining clean separation
  - **PDF Service Update**: `VendorPdfServiceImpl.generatePdf()` now computes:
    - Back-calculates taxable value from GST-inclusive lineTotal: `taxable = lineTotal / (1 + gstPercentage/100)`
    - Computes gstAmount as `lineTotal - taxable` and stores per-item for PDF usage
    - Sums taxable values for subtotal (not lineTotals)
    - `totalGst` by summing all item `gstAmount` values
    - `cgst` and `sgst` as `totalGst / 2` each with HALF_UP rounding
    - `finalTotal` as `subtotal + totalGst` (matches original GST-inclusive total)
    - Passes all values to template context
  - **Template Update**: `vendor_po.html` now displays:
    - GST % and GST Amt columns per item in product table
    - Dynamic subtotal, CGST, SGST, and finalTotal from backend context
    - Removed hardcoded 9% calculations, replaced with computed values
- **Audit Safety**: GST amounts are stored as snapshots at PO creation time, ensuring invoices remain unchanged even if product GST rates change later
- **Mixed GST Support**: System now correctly handles products with different GST percentages in the same PO
- **Design Decision**: System stores GST-inclusive prices in DB/UI, but PDF shows proper tax breakup (taxable + GST) via back-calculation at PDF generation layer only
- **Test Documentation**: Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with test cases VPO-09 through VPO-15 covering GST calculation logic
- **Status**: ✅ **COMPLETED** - Accounting-grade GST calculation with per-item storage, audit-safe design, and industry-standard implementation

## PDF-Only GST Back-Calculation Implementation (2026-04-12)
- **Updated PDF service to back-calculate taxable values from GST-inclusive prices:**
  - **Design Decision**: DB/UI store GST-inclusive prices (unitPrice, lineTotal), PDF shows tax breakup (taxable + GST)
  - **Implementation**: `VendorPdfServiceImpl.generatePdf()` now:
    - Loops through items and back-calculates: `taxable = lineTotal / (1 + gstPercentage/100)`
    - Computes `gstAmount = lineTotal - taxable` per item
    - Stores gstAmount on item for PDF template usage
    - Calculates taxableRate per unit: `taxable / quantity`
    - Sums taxable values (not lineTotals) for subtotal
    - Splits totalGst into cgst/sgst (50/50 split)
    - finalTotal = subtotal + totalGst (matches original inclusive total)
  - **Fix**: Corrected finalTotal calculation - was previously double-counting GST by adding to already-inclusive subtotal
  - **Critical Fix**: Added transient `taxableRate` field to `VendorPoItem` and updated PDF template to display taxableRate (pre-GST unit price) instead of unitPrice (GST-inclusive) in Rate column
  - **No Breaking Changes**: UI/DB remain unchanged, only PDF generation layer modified
  - **Test Documentation**: Updated VPO-12, VPO-13, and VPO-14 in `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` to reflect back-calculation logic and taxableRate display
- **IGST Logic**: Not implemented yet - Company and Vendor entities lack `state` fields needed for intra-state (CGST/SGST) vs inter-state (IGST) determination
- **Status**: ✅ **COMPLETED** - PDF-only GST back-calculation with proper tax breakup display and correct Rate column showing taxable value

## IGST vs CGST/SGST State-Based GST Upgrade (2026-04-12)
- **Implemented ERP-level GST taxation system with intra-state (CGST+SGST) vs inter-state (IGST) logic:**
  - **Entity Updates**: Added `state` field using `IndianState` enum to `Company` and `Vendor` entities with @Enumerated(EnumType.STRING) for GST state comparison
  - **Database Migration**: V26__add_state_to_companies_and_vendors.sql adds `state` column to both companies and vendors tables
  - **State Enum**: Created `IndianState` enum with all 37 Indian states/union territories, GST codes (e.g., Maharashtra="27", Gujarat="24"), display names, and lookup methods `fromCode()` and `fromDisplayName()` (case-insensitive)
  - **PDF Service Update**: `VendorPdfServiceImpl.generatePdf()` now:
    - Compares company state vs vendor state using IndianState enum (exact match) to determine intra-state vs inter-state
    - Sets `isIntraState=true` when states match (same state), `false` when different or null
    - Splits totalGst into cgst/sgst (50/50) for intra-state, uses full totalGst as igst for inter-state
    - Passes `isIntraState`, `igst`, `cgst`, `sgst` to template context
  - **Template Update**: `vendor_po.html` now conditionally displays:
    - CGST + SGST rows when `isIntraState=true` (intra-state transactions)
    - IGST row when `isIntraState=false` (inter-state transactions)
    - Subtotal and finalTotal in all cases
  - **Test Coverage**: Added 5 new test cases to `VendorPdfServiceIntegrationTest.java`:
    - `generatePdf_intraState_shouldUseCgstAndSgst` - same state scenario using IndianState enum
    - `generatePdf_interState_shouldUseIgst` - different states scenario using IndianState enum
    - `generatePdf_nullStates_shouldDefaultToInterState` - null states default to IGST
    - `generatePdf_nullCompanyState_shouldDefaultToInterState` - null company state
    - `generatePdf_nullVendorState_shouldDefaultToInterState` - null vendor state
  - **Enum Tests**: Created `IndianStateTest.java` with 11 test cases covering:
    - Code lookup (valid/invalid/null)
    - Display name lookup (valid/invalid/null, case-insensitive)
    - State count verification (37 states)
    - Specific state code verification (Maharashtra, Gujarat, Karnataka, Delhi)
- **Audit Safety**: GST amounts remain stored as snapshots at PO creation time; state comparison only affects PDF display layer
- **Design Decision**: State comparison happens at PDF generation time, allowing future state updates without affecting historical POs
- **Test Documentation**: Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with test cases VPO-16 through VPO-19 covering IGST logic, state enum, and entity changes
- **Status**: ✅ **COMPLETED** - ERP-level GST taxation system with dynamic CGST/SGST vs IGST based on state comparison

## PDF Number Formatting with Commas (2026-04-12)
- **Added DecimalFormat to format all numeric values with comma separators for cleaner display:**
  - **Implementation**: `VendorPdfServiceImpl.generatePdf()` now:
    - Uses `DecimalFormat("#,##0.00")` to format all numeric values
    - Formats totals (subtotal, cgst, sgst, finalTotal) as strings with comma separators
    - Added transient formatted string fields to `VendorPoItem`: `formattedTaxableRate`, `formattedGstAmount`, `formattedLineTotal`
    - Formats item-level values (taxableRate, gstAmount, lineTotal) as strings
    - Passes formatted strings to template context instead of raw BigDecimal values
  - **Template Update**: `vendor_po.html` now displays:
    - `formattedTaxableRate` in Rate column (e.g., "188.57" instead of "188.56999999999997")
    - `formattedGstAmount` in GST Amt column (e.g., "9.43" instead of "9.430000000000015")
    - `formattedLineTotal` in Amount column (e.g., "10,714.29" instead of "10714.29")
    - Formatted totals with comma separators (e.g., "10,714.29" instead of "10714.29")
  - **No Breaking Changes**: UI/DB remain unchanged, only PDF generation layer modified
  - **Test Documentation**: Updated VPO-13 in `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` to reflect number formatting
- **Status**: ✅ **COMPLETED** - All PDF numeric values now display with proper comma separators and consistent decimal formatting

## Current Baseline (2026-03-20)
- Existing automated tests before this update:
  - `src/test/java/com/example/ordermanager/platform/aspect/MethodLoggingAspectTest.java`
  - `src/test/java/com/example/ordermanager/platform/config/GlobalModelAttributesTest.java`
  - `src/test/java/com/example/ordermanager/platform/config/SecurityConfigCsrfTest.java`
  - `src/test/java/com/example/ordermanager/dashboard/view/DashboardUrgentNotificationSanitizationTest.java`
- Added end-to-end lifecycle automation baseline:
  - `src/test/java/com/example/ordermanager/company/workflow/CompanyLifecycleWorkflowTest.java`
- Added service/controller coverage batch:
  - `src/test/java/com/example/ordermanager/company/service/CompanyServiceTest.java`
  - `src/test/java/com/example/ordermanager/user/service/UserServiceTest.java`
  - `src/test/java/com/example/ordermanager/client/service/ClientServiceTest.java`
  - `src/test/java/com/example/ordermanager/vendor/service/VendorServiceTest.java`
  - `src/test/java/com/example/ordermanager/user/controller/AuthControllerTest.java`
- Added complete test-case inventory:
  - `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md`

## Batch Completed (2026-03-28 - Mandatory Form Fields + Disabled Submit UX)
- Updated form UX to enforce required fields with disabled submit-until-complete behavior:
  - `src/main/resources/templates/orders/form.html`
  - `src/main/resources/templates/clients/form.html`
  - `src/main/resources/templates/vendors/form.html`
  - `src/main/resources/templates/products/form.html`
- Order form now treats all fields except notes as mandatory (including product rows, PO/order no, dates, status, client) and keeps submit disabled until complete.
- Client and Vendor forms now require all fields except address; Product form now requires product name, brand, category, and vendor.
- Added/updated template tests:
  - `src/test/java/com/example/ordermanager/client/controller/ClientFormTemplateTest.java` (new)
  - `src/test/java/com/example/ordermanager/order/controller/OrderFormTemplateTest.java`
  - `src/test/java/com/example/ordermanager/vendor/controller/VendorFormTemplateTest.java`
  - `src/test/java/com/example/ordermanager/product/controller/ProductFormTemplateTest.java`
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with ORDC-13, CLI-06, VEN-07, PRD-09.

## What Is Covered Now
- Automated workflow chain: company registration -> email verification -> owner approval -> admin user creation -> client creation -> vendor creation -> order create/edit.
- Field formatting assertions included:
  - client name uppercase
  - vendor company uppercase
  - title-case contact names/product names
- Approval/login gate assertions included via `CompanyService.canUsersLogin`.

## Remaining Execution Work (Implementation Checklist)
- [ ] Add controller tests for all mappings listed in `CONTROLLER_SERVICE_TEST_CASES.md`
- [ ] Add unit tests for each service edge-case ID in `CONTROLLER_SERVICE_TEST_CASES.md` (CompanyService/UserService baseline started)
- [ ] Add REST error mapping tests for `/api/orders/{id}` not-found and invalid payload handling
- [ ] Add password-reset security edge tests (`TooManyAttemptsException`, token expiry) (TooManyAttempts controller path covered)
- [ ] Add owner-company access toggle edge tests (`APPROVED` gate for reactivation)

## Planned Work (2026-04-04 — Vendor PO feature)
This planned batch adds tenant-scoped Vendor Purchase Order (Vendor PO) support: creation, storage, PDF generation, and email delivery. All changes MUST follow tenant rules: use `SecurityContextHelper.getCompanyIdFromContext()` and repository methods like `findByCompanyId(...)`.

Implementation checklist
- [ ] Add Flyway migration(s): `V{N}__add_vendor_purchase_orders.sql` (tables: `vendor_purchase_order`, `vendor_purchase_order_item`, company/vendor FKs)
- [ ] Extend `Vendor` entity and admin vendor form to store `gstn` (add field, template, and DB migration if needed)
- [ ] Extend `Product` entity to add `hsnCode` and `unit` fields; update `products/form.html` and migrations
- [ ] Create `VendorPo` & `VendorPoItem` entities, `VendorPoStatus` enum with `isFinal()`/`getDisplayName()` helpers
- [ ] Add `VendorPoRepository` with tenant-scoped finder methods
- [ ] Implement `VendorPoService` + `VendorPoServiceImpl` (always derive `companyId` via `SecurityContextHelper`)
- [ ] Add `VendorPoController` (MVC) and `VendorPoRestController` (PATCH API for status updates)
- [ ] Add Thymeleaf templates: `vendor/list.html`, `vendor/form.html`, `vendor/view.html`, `vendor/pdf/vendor_po.html`
- [ ] Implement PDF generation service (Thymeleaf -> HTML -> PDF) and wire into `VendorPoService.generatePdf(...)`
- [ ] Implement email send flow (use existing `EmailService`/`BrevoEmailService` pattern) to attach PO PDF and email vendor + company admin(s)
- [ ] Add unit tests: `VendorPoServiceTest`, `VendorPoEmailServiceTest`
- [ ] Add controller tests: `VendorPoControllerTest`, `VendorPoRestControllerTest`
- [ ] Add template tests: `VendorPoTemplateTest` to assert key PDF HTML fields (vendor name, GSTN, PO no, product rows, totals)
- [ ] Add integration test: `VendorPoIntegrationTest` (end-to-end create -> PDF -> email attach; mock external Brevo client)

Acceptance criteria (test mapping)
- Vendor tab shows Vendor List + Vendor PO (template/controller test)
- Vendor GSTN stored and displayed (vendor tests + PDF template test)
- Vendor PO can be created and saved (service/controller tests)
- Vendor PO list is company-filtered (repository/controller tests)
- PDF is generated correctly (template + integration tests)
- Email sent with correct recipients and PDF attached (integration test)
- Multi-tenant isolation maintained (cross-company access failure tests)

Notes
- Follow existing patterns used by `Order` and `OrderItem` entities for multi-product rows and form handling.
- Add at least one happy-path and one edge/failure-path test per new controller/service method as mandated by repository rules.

## Batch Completed (2026-03-20)
- Implemented `CompanyServiceTest` with happy + edge coverage for:
  - `registerCompanyWithAdmin`
  - `deactivateCompany`
  - `activateCompany` missing-company failure
  - `canUsersLogin`
- Implemented `UserServiceTest` with happy + edge coverage for:
  - `createUserByAdmin`
  - duplicate username validation
  - `updateUserByAdmin` email-change re-verification path
  - blank-email validation failure
- Implemented `AuthControllerTest` with happy + edge coverage for:
  - `/signup` redirect policy
  - `/verify` success/invalid token
  - forgot-password unknown user
  - verify-reset-code `TooManyAttemptsException`
  - verify-reset-code success session handoff
  - reset-password session enforcement and success flow
- Implemented international mobile normalization coverage:
  - `CompanyServiceTest` now verifies owner mobile normalization during registration
  - `UserServiceTest` now verifies normalized mobile persistence and invalid-mobile rejection
  - Added `ClientServiceTest` for phone normalization and invalid phone rejection
  - Added `VendorServiceTest` for phone normalization and invalid phone rejection

## Batch Completed (2026-03-23)
- Added `src/test/java/com/example/ordermanager/client/controller/ClientControllerTest.java` with:
  - happy path for `saveClient` redirect success
  - failure path for phone-validation exception mapping to `error` and `phoneError` model attributes
- Updated `clients/form.html` to show backend `error` alert and inline phone error under the phone widget.
- Added `src/test/java/com/example/ordermanager/vendor/controller/VendorControllerTest.java` with:
  - happy path for `saveVendor` redirect success
  - failure path for phone-validation exception mapping to `error` and `phoneError` model attributes
- Updated `vendors/form.html` and `VendorController` to show backend `error` alert and inline phone error under the vendor phone widget for both create and edit submissions.
- Added `src/test/java/com/example/ordermanager/admin/controller/AdminControllerTest.java` with:
  - happy path for `addUser` redirect success
  - failure path for mobile-validation exception mapping to `error` and `mobileError` model attributes in add form
  - happy path for `updateUser` redirect success
  - failure path for mobile-validation exception mapping to `error` and `mobileError` model attributes with refreshed user data in edit form
- Updated `AdminController.addUser()` and `updateUser()` to return form view on `IllegalArgumentException` (instead of redirect) with inline `mobileError` attribute for UX consistency with ClientController and VendorController
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with new test case IDs for mobile validation error handling (ADM-04, ADM-12)


## Rule For Every Development Cycle
- Mandatory: each new or modified controller/service method must ship with dedicated automated tests.
- PR readiness check:
  1. Test added/updated for happy path
  2. Test added/updated for at least one failure/edge path
  3. `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` updated when behavior changes
  4. `docs/testing/TEST_PROGRESS.md` updated with what was completed in this session

## Batch Completed (2026-03-24)
- Updated `AdminController.addUser()` success path to use `RedirectAttributes.addFlashAttribute("message", ...)` so success feedback survives redirect to `admin/users/list`.
- Confirmed `AdminController.updateUser()` success path uses flash message only (not model) to avoid lost messages after redirect.
- Updated `admin/users/list.html` to render flash-backed `message` and `error` alerts.
- Updated `admin/users/form.html` and `admin/users/form-edit.html` to render generic `error` alerts for non-mobile validation failures.
- Extended `AdminControllerTest` to assert success flash messages for both add and update flows.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` to reflect flash-message expectations for ADM-03 and ADM-11.
- Updated `VendorController.saveVendor()` to set flash `message` on redirect with separate text for add vs update success.
- Updated `vendors/list.html` to render flash-backed `message` and `error` alerts so vendor add/update feedback is visible.
- Extended `VendorControllerTest` with add/update success flash assertions and updated method signatures to include `RedirectAttributes`.
- Updated `VendorController.deleteVendor()` to set flash `message` on success and flash `error` on failure.
- Extended `VendorControllerTest` with vendor delete happy/failure path assertions for redirect flash messages.
- Updated `ClientController.saveClient()` to set flash `success` on redirect with separate text for add vs update success.
- Extended `ClientControllerTest` with add/update success flash assertions and updated method signature to include `RedirectAttributes`.
- Updated `OrderController.saveOrder()`, `updateOrder()`, and `deleteOrder()` to set flash `message` on redirect for create/update/delete success.
- Updated `orders/list.html` to render flash-backed `message` and `error` alerts so create/update/delete feedback is visible.
- Updated `orders/form.html` to render `error` alerts for same-request validation failures.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` to reflect order flash-message expectations for ORDC-03, ORDC-06, ORDC-07.
- Added `src/test/java/com/example/ordermanager/order/controller/OrderControllerTest.java` with comprehensive coverage for:
  - happy path for `saveOrder` (create) redirect success with flash `message`
  - failure path for `saveOrder` exception handling with error attribute and form reload
  - unauthenticated state (`IllegalStateException`) redirect to login
  - happy path for `updateOrder` redirect success with flash `message`
  - happy path for `deleteOrder` redirect success with flash `message`
  - edit/duplicate order happy and not-found paths

## Batch Completed (2026-03-26)
- Added `account_active` separation from email verification:
  - `enabled` now remains verification-only
  - admin activate/deactivate flow now updates `accountActive`
- Updated login gating in `CustomUserDetailsService` to block inactive users with:
  - `User is inactive. Contact Admin for account activation.`
- Updated admin users list toggle in `admin/users/list.html` to use `user.accountActive` for Active/Inactive action state.
- Added migration `src/main/resources/db/migration/V11__add_user_account_active_flag.sql` with safe backfill + not-null default.
- Updated tests:
  - `src/test/java/com/example/ordermanager/user/service/UserServiceTest.java` (`setUserActive` + defaults)
  - `src/test/java/com/example/ordermanager/admin/controller/AdminControllerTest.java` (toggle status uses accountActive; fixed premature class-closing brace)
  - `src/test/java/com/example/ordermanager/company/workflow/CompanyLifecycleWorkflowTest.java` (new users default active)
  - `src/test/java/com/example/ordermanager/config/CustomUserDetailsServiceTest.java` (inactive vs unverified vs success paths)

## Batch Completed (2026-03-26 — Overdue Delivery Alerts)
- Fixed dashboard urgent-order alerts to continue showing for overdue undelivered orders (delivery date in the past) not just orders due in the next 7 days.
- **`OrderRepository`**: added `findByCompanyIdAndDeliveryDateLessThanEqual` to fetch all orders with delivery date ≤ a given cutoff (includes overdue + upcoming up to today+7).
- **`OrderService.getUrgentOrdersByCompanyId`**: replaced `findByCompanyIdAndDeliveryDateBetween(today, today+7)` with `findByCompanyIdAndDeliveryDateLessThanEqual(today+7)`; overdue orders now remain in the alert set until their status becomes final.
- **`dashboard.html`**: updated `daysText` calculation to display `"X days overdue"` for past-due orders instead of the broken `"In -X days"`.
- Added `ORS-08` through `ORS-11` test cases in `OrderServiceTest` covering: overdue non-final included, final-status excluded, sort order (overdue-first), and beyond-7-day boundary.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with ORS-07 through ORS-11.

## Batch Completed (2026-03-26 — Dashboard Alert Range Alignment)
- Updated `DashboardController.dashboard()` so urgent alert cards are shown only when the order's `orderDate` falls within the currently selected `startDate/endDate` filter.
- Added guard logic to exclude urgent-alert candidates with null `orderDate`.
- Added `src/test/java/com/example/ordermanager/dashboard/controller/DashboardControllerTest.java` with happy + edge coverage for date-range-aligned urgent notifications.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `DASH-05` and `DASH-06`.

## Batch Completed (2026-03-27 — Add User Form Field Layout)
- Updated `src/main/resources/templates/admin/users/form.html` layout to show:
  - row 1: `username` + `password`
  - row 2: `mobileNumber` + `email`
- Added `src/test/java/com/example/ordermanager/admin/controller/AdminUserFormTemplateTest.java` with:
  - happy-path assertion for source field order (`username -> password -> mobileNumber -> email`)
  - edge assertion that phone widget ids/init call remain unchanged



## Batch Completed (2026-03-27 — Product Feature + Multi-Product Orders)
- Added `Product` entity (`product/entity/Product.java`) with fields: name, similarName, description, brand, category, price, vendor (ManyToOne), company (ManyToOne).
- Added `OrderItem` entity (`order/entity/OrderItem.java`) for multi-product orders: order, product (nullable), productName, quantity, unitPrice.
- Added `Order.orderItems` (`@OneToMany(cascade=ALL, orphanRemoval=true)`).
- Added `ProductRepository` (`product/repository/ProductRepository.java`) and `OrderItemRepository` (`order/repository/OrderItemRepository.java`).
- Added `ProductService` with company-scoped CRUD, title-case formatting, vendor resolution.
- Added `ProductController` with list (+ orderUsageMap), new/edit/save/delete endpoints.
- Added `ProductOrderRef` DTO for order link display in product list.
- Modified `OrderController`: added `ProductService` dependency; `showCreateForm`, `showEditForm`, `duplicateOrder` now pass products; `saveOrder` and `updateOrder` accept `itemProductIds[]`, `itemQuantities[]`, `itemUnitPrices[]` arrays and call `buildOrderItems()`.
- Modified `OrderService.createOrderWithCompany()` and `patchOrder()` to call `syncLegacyFieldsFromItems()` which syncs `productName` and `quantity` legacy fields from orderItems for dashboard/list display.
- Added Flyway migration `V13__add_products_and_order_items.sql`.
- Added `products/list.html` with search bar, vendor column, order usage link column, delete modal.
- Added `products/form.html` with name, similarName, description, brand, category, price, and vendor dropdown.
- Updated `orders/form.html`: replaced product text field with dynamic multi-product rows (dropdown + qty + unit price), JS for add/remove rows and price auto-fill.
- Updated `dashboard.html`: truncate product name on card to 8 chars via `#strings.abbreviate`; full product name still shown in double-click modal.
- Updated `fragments/unified-navbar.html`: added Products nav link.
- Updated `OrderControllerTest` to pass `ProductService` mock and new `saveOrder`/`updateOrder` method signatures.
- Added `ProductControllerTest` with 7 test cases covering list, add/update success, error path, and delete happy/failure paths.
- Updated `CONTROLLER_SERVICE_TEST_CASES.md` with PRD-01 through PRD-06.

## Batch Completed (2026-03-27 — Nested Create Return Flow + Draft Resume)
- Updated `orders/form.html` with session-based draft persistence (`sessionStorage`) so in-progress order fields and dynamic product rows are restored after navigating away.
- Updated order form Add Product action to save draft and navigate to `/products/new?returnTo=...`.
- Updated `ProductController` (`newProductForm`, `editProduct`, `saveProduct`) to accept `returnTo`, validate allowed internal prefixes, and redirect back to order/product context on successful save.
- Updated `products/form.html` with hidden `returnTo`, session-based draft persistence, and Add Vendor action that navigates to `/vendors/new?returnTo=...` while preserving product draft.
- Updated `VendorController` (`newVendorForm`, `editVendor`, `saveVendor`) to accept `returnTo`, validate allowed internal prefixes, and redirect back to product context on successful save.
- Updated `vendors/form.html` with hidden `returnTo` and context-aware Back/Cancel links.
- Extended tests:
  - `src/test/java/com/example/ordermanager/product/controller/ProductControllerTest.java` (returnTo happy + invalid-edge redirects, model propagation)
  - `src/test/java/com/example/ordermanager/vendor/controller/VendorControllerTest.java` (returnTo happy + invalid-edge redirects, model propagation)
  - `src/test/java/com/example/ordermanager/order/controller/OrderFormTemplateTest.java` (draft + Add Product link hooks)
  - `src/test/java/com/example/ordermanager/product/controller/ProductFormTemplateTest.java` (returnTo hidden field + Add Vendor hook)
  - `src/test/java/com/example/ordermanager/vendor/controller/VendorFormTemplateTest.java` (returnTo hidden field + context link expression)

## Batch Completed (2026-03-27 — Follow-up ReturnTo Regression Fix)
- Fixed product-save redirect reliability by hardening `ProductController.sanitizeReturnTo` to normalize URL-encoded `returnTo` values (for example `%2Forders%2Fedit%2F42`).
- Updated `products/form.html` to include `returnTo` in form action query params in addition to hidden field, so context survives even if hidden payload is missed.
- Updated `orders/form.html` so both New Product links are server-rendered with `returnTo` context; removed the old target-blank path that could bypass context.
- Kept JS draft-save behavior but now navigates using rendered link URL to avoid rebuilding/losing context.
- Added regression coverage:
  - `ProductControllerTest.saveProduct_withEncodedReturnTo_redirectsToDecodedOrderPath`
  - `OrderFormTemplateTest` assertion for returnTo-aware New Product links
  - `ProductFormTemplateTest` assertion for returnTo-aware form action

## Batch Completed (2026-03-27 — Hotfix for Comma-Joined ReturnTo Values)
- Fixed live 500 path issue (`/orders/edit/{id},/orders/edit/{id}`) caused by duplicate `returnTo` values being merged into a comma-joined string by request binding.
- Updated `ProductController` and `VendorController` sanitization to decode and normalize `returnTo`, then collapse comma-joined duplicates to a single canonical path before allowlist checks.
- Added/updated regression tests:
  - `ProductControllerTest.saveProduct_withDuplicateCommaJoinedReturnTo_redirectsToSingleOrderPath`
  - `VendorControllerTest.saveVendor_withDuplicateCommaJoinedReturnTo_redirectsToSingleProductPath`
  - Updated vendor returnTo expectations to normalized decoded values.

## Batch Completed (2026-03-27 — Derived Order Totals + Edit Draft Fix)
- Updated `OrderService.createOrderWithCompany()` and `patchOrder()` to derive persisted order-level `quantity` and `totalAmount` from `orderItems` instead of trusting manual form entry.
- Added transient `Order` display helpers for item-based summaries so views can render `Product A [2], Product B [5]` without duplicating logic.
- Updated `orders/form.html` to remove manual order-level Qty/Total inputs, add live calculated summary fields, and replace fragile `innerHTML` draft persistence with structured row data.
- Fixed the edit-after-save blank product/qty bug by clearing order draft state on submit and restoring row values from structured data rather than stale HTML.
- Updated `orders/list.html` and `admin/order-statistics.html` to remove the separate Qty column and show per-product quantities inline in the product summary.
- Updated `dashboard.html` and `DashboardController` so dashboard cards/urgent payloads use item-based product summaries with quantities in brackets.
- Added/updated regression coverage:
  - `OrderServiceTest` for create/update derived totals (`ORS-12`, `ORS-13`)
  - `DashboardControllerTest` for item-summary urgent payload
  - `DashboardUrgentNotificationSanitizationTest` for summary-only notification text
  - `OrderFormTemplateTest` for calculated summary UI + structured draft persistence
- Verified with targeted Maven test suite: `OrderServiceTest`, `OrderControllerTest`, `OrderFormTemplateTest`, `DashboardControllerTest`, `DashboardUrgentNotificationSanitizationTest`, `ProductControllerTest`, `VendorControllerTest`, `ProductFormTemplateTest`, `VendorFormTemplateTest` (56 tests passing).

## Batch Completed (2026-03-27 — Order Date Validation Guard)
- Added service-level validation in `OrderService` so `deliveryDate` cannot be before `orderDate` for both create and update flows.
- Updated `OrderController` create/update error handling to surface validation errors back on `orders/form` and populate `dateError` for inline date feedback.
- Updated `orders/form.html` to show `dateError` directly below the Delivery Date input with invalid styling.
- Added/updated regression coverage:
  - `OrderServiceTest` happy + failure cases for valid/invalid order-vs-delivery date combinations.
  - `OrderControllerTest` validation failure path asserting both top-level error and inline `dateError` model attribute.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ORDC-10` and `ORS-14`.

## Batch Completed (2026-03-27 — Client-Side Date Guard UX)
- Updated `orders/form.html` with client-side `validateOrderDatesOnClient()` pre-submit/date-change validation so delivery date cannot be earlier than order date.
- Added inline client feedback container `dateClientError` adjacent to the Delivery Date input, aligned with backend validation message text.
- Extended `OrderFormTemplateTest` assertions for client-side date-validation hook presence (`dateClientError`, validation function, and error copy).
- Refined `ORDC-10` in `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` to explicitly cover both client-side and server-side validation paths.

## Batch Completed (2026-03-27 — Order Statistics Total Value Summaries)
- Updated `AdminController.showOrderStatistics()` to add:
  - `totalOrderValue` (sum across grouped client stats)
  - `selectedClientTotalValue` (sum for drill-down order list)
- Updated `admin/order-statistics.html` to render total value summaries in both places:
  - top summary pills for grouped "Orders by Client"
  - drill-down header for selected client orders list
- Extended `AdminControllerTest` coverage with total-value assertions for default, grouped, and drill-down cases (including null order amounts).
- Added `src/test/java/com/example/ordermanager/admin/controller/AdminOrderStatisticsTemplateTest.java` to lock template bindings for `totalOrderValue` and `selectedClientTotalValue`.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ADM-19` and `ADM-20`.

## Batch Completed (2026-03-27 — Owner Pending Approval Contact Details)
- Updated `OwnerManagementService.getPendingCompanySummaries()` to include first admin contact details (first name, last name, email, phone) per pending company.
- Extended `OwnerCompanySummary` with admin contact fields used by owner views.
- Updated `owner/dashboard.html` pending approvals table to replace the `Users` column with an `Admin Contact` column showing name/email/phone and a null-safe fallback message.
- Added/updated regression coverage:
  - `src/test/java/com/example/ordermanager/owner/OwnerManagementServiceTest.java` for pending-summary admin-contact happy + edge (missing-admin) paths.
  - `src/test/java/com/example/ordermanager/owner/OwnerDashboardTemplateTest.java` for pending table column/content bindings.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `OWN-06` and `OMS-04`.

## Batch Completed (2026-03-28 — Order Activity Audit Log)
- Added `V14__add_order_activity_log.sql` Flyway migration: `order_activities` table (orderId as plain column, no FK so log survives order deletion; companyId FK to companies; indexes on company_id, activity_at, order_id).
- Added `ActivityType` enum (`CREATED`, `STATUS_CHANGED`, `UPDATED`, `DELETED`) in `order/entity/`.
- Added `OrderActivity` entity with denormalized `orderId`, `orderPoNo`, `orderClientName`, `actorUsername`, `actorFullName`, `activityAt`, `companyId`.
- Added `OrderActivityRepository` with JPQL tenant-scoped search query across PO, client, actor, and description fields.
- Added `OrderActivityService` with `logCreated`, `logStatusChanged`, `logUpdated`, `logDeleted`, and `getActivities` methods.
- Updated `OrderController`:
  - `saveOrder` → log CREATED after successful create.
  - `updateOrder` → pre-fetch old order, log STATUS_CHANGED if status changed else UPDATED.

## Batch Completed (2026-03-28 - Owner Fee Submit Access-Denied Fix)
- Fixed owner company fee modal form submission in `src/main/resources/templates/owner/companies.html` by adding CSRF hidden input (`_csrf.parameterName` / `_csrf.token`) to `setFeeForm`.
- Replaced hardcoded JS action path construction with server-rendered per-company URL hook (`th:data-set-fee-url`) to keep posting robust under context paths.
- Added regression template test `src/test/java/com/example/ordermanager/owner/OwnerCompaniesTemplateTest.java` to assert CSRF token wiring + dynamic action assignment.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `OWN-07` coverage entry.

## Batch Completed (2026-03-28 - Admin Payment Submit Access-Denied Fix)
- Fixed admin payment submission form in `src/main/resources/templates/admin/payments.html` by adding CSRF hidden input (`_csrf.parameterName` / `_csrf.token`) to the `POST /admin/payments/add` form.
- Added regression template test `src/test/java/com/example/ordermanager/admin/controller/AdminPaymentsTemplateTest.java` to lock form action + CSRF token presence.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ADM-23` coverage entry.

## Batch Completed (2026-03-28 - Payment Reminder Moved to Order Dashboard)
- Moved payment reminder ticker UI from `src/main/resources/templates/admin/dashboard.html` to `src/main/resources/templates/dashboard.html`.
- Updated `DashboardController` to populate `paymentReminder` and show it for admin tenant users on `/dashboard`.
- Updated `AdminController.adminDashboard()` to stop binding payment reminder model data.
- Updated tests:
  - `src/test/java/com/example/ordermanager/dashboard/controller/DashboardControllerTest.java` (admin + non-admin reminder behavior)
  - `src/test/java/com/example/ordermanager/admin/controller/AdminControllerTest.java` (admin dashboard no reminder model)
  - `src/test/java/com/example/ordermanager/dashboard/view/DashboardUrgentNotificationSanitizationTest.java` (ticker markup presence)
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `DASH-08`.

## Batch Completed (2026-03-28 - Product Usage List Capped to Latest 3 Orders)
- Updated `src/main/java/com/example/ordermanager/product/controller/ProductController.java` to cap each product's `orderUsageMap` entries to the latest 3 unique orders (sorted by newest order id first).
- Added regression test `src/test/java/com/example/ordermanager/product/controller/ProductControllerTest.java` to verify dedupe + latest-three ordering behavior.
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `PRD-09`.
  - `deleteOrder` → capture order info before deletion, log DELETED after.
- Updated `OrderRestController` (dashboard drag-drop PATCH) → log STATUS_CHANGED when status changes.
- Added `GET /admin/order-activity` to `AdminController` with default 1-month range and free-text search.
- Added `admin/order-activity.html` template: date range + search filter bar, result count, activity table with color-coded badges, status from→to chips, actor column.
- Added "Order Activity Log" card to `admin/dashboard.html`.
- Updated `fragments/unified-navbar.html` to mark Admin Panel link active on `admin-order-activity` page.
- Added `src/test/java/com/example/ordermanager/order/service/OrderActivityServiceTest.java` with 8 tests (ACT-01 through ACT-08).
- Updated `AdminControllerTest` constructor with `OrderActivityService` mock.
- Updated `OrderControllerTest` constructor with `OrderActivityService` mock.
- Verified with targeted suite: 54 tests passing (OrderActivityServiceTest, OrderControllerTest, OrderServiceTest, AdminControllerTest).
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with ADM-21 and ACT-01 through ACT-08.

## Batch Completed (2026-03-28 — Dashboard Drag-Drop Status Revert Fix)
- Fixed dashboard card snap-back after drag-drop where status actually saved but the UI reverted until refresh.
- Root cause: `PATCH /api/orders/{id}` returned the full `Order` entity after recent eager-loading/audit changes, making the dashboard vulnerable to response serialization issues while the DB update itself still succeeded.
- Updated `OrderRestController.patchOrder()` to:
  - use tenant context (`companyId`) via `SecurityContextHelper`
  - call new tenant-safe `OrderService.patchOrderForCompany(...)`
  - return a small status metadata payload (`status`, `displayName`, `badgeColor`) instead of serializing the whole `Order`
- Refactored `OrderService` patch logic into a shared helper and added `patchOrderForCompany(...)` for tenant-safe status updates.
- Updated `dashboard.html` drag-drop JS to consume the small PATCH response and refresh card `data-status-display` / `data-badge-color` locally on success.
- Added regression coverage:
  - `OrderRestControllerTest` (happy path + cross-tenant/not-found edge)
  - `OrderServiceTest` (`patchOrderForCompany` happy + edge)
- Verified with targeted suite: `DashboardControllerTest`, `OrderControllerTest`, `OrderRestControllerTest`, `OrderServiceTest` (38 tests passing).
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ORDA-02` contract change and `ORS-16`.

## Batch Completed (2026-03-28 — Remove Legacy Order customer_name + Detailed Activity Diffs)
- Removed persistence dependence on the legacy `orders.customer_name` field:
  - `Order.customerName` is now transient-only compatibility state (computed from `client.name` when available)
  - Added Flyway migration `V15__drop_legacy_order_customer_name.sql` to backfill `client_id` from `customer_name` where possible, then drop the old column
- Updated `OrderRepository` statistics queries to stop referencing `o.customerName` and instead:
  - group by `client.id` / `client.name`
  - expose a nullable-client `Unknown` group for orphan legacy rows
  - use a no-client drill-down query instead of customer-name matching
- Updated `OrderService` to resolve posted `client.id` values through new tenant-scoped `ClientRepository.findByIdAndCompanyId(...)` during create/update so the saved order and audit log always use the real client name.
- Updated `OrderController.updateOrder()` to use tenant-scoped `patchOrderForCompany(...)` and to log detailed diffs against the pre-update order snapshot.
- Updated `OrderController.duplicateOrder()` to copy the `client` relationship directly instead of the old transient customer name.
- Enhanced `OrderActivityService.logUpdated(...)` to store multiline before/after change descriptions for tracked fields:
  - Client
  - PO / Order No
  - Products
  - Status
  - Order Date
  - Delivery Date
  - Order Note
  - Total Amount
- Updated `admin/order-activity.html` to render multiline descriptions with preserved line breaks.
- Added/updated regression coverage:
  - `OrderActivityServiceTest` now verifies detailed diff descriptions and client-backed activity names
  - `OrderServiceTest` now verifies tenant-scoped client resolution and Unknown-group drill-down behavior
  - `OrderControllerTest` now verifies missing-order redirect on update and tenant-scoped form patching
  - `CompanyLifecycleWorkflowTest` updated for the new `OrderService` constructor + client resolution behavior
- Verified with targeted suite: `OrderServiceTest`, `OrderActivityServiceTest`, `OrderControllerTest`, `OrderRestControllerTest`, `CompanyLifecycleWorkflowTest`, `AdminControllerTest`, `DashboardControllerTest` (62 tests passing).
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ORDC-12`, `ORS-17`, and refined `ACT-04`.

## Batch Completed (2026-03-28 — Activity Log Retention + Pagination)
- Implemented per-company activity retention cap in `OrderActivityService`: only latest 100 rows are retained; older rows are deleted from DB.
- Added repository support in `OrderActivityRepository` for:
  - `countByCompanyId`
  - fetching latest retained IDs (top 100)
  - deleting rows outside retained ID set
  - paged date/search query (`Page<OrderActivity>`) for activity listing
- Updated all activity write flows (`logCreated`, `logStatusChanged`, `logUpdated`, `logDeleted`) to save + trim consistently.
- Replaced list-based activity read with paged API (`getActivitiesPage`) using fixed page size 20 and page normalization.
- Updated `AdminController.showOrderActivity` to accept `page` query param and expose `activities`, `totalCount`, `currentPage`, `totalPages`.
- Updated `admin/order-activity.html` with pagination controls (Prev/Next + page numbers) while preserving date/search filters.
- Added/updated tests:
  - `OrderActivityServiceTest`: retention trimming, paged retrieval, blank-search normalization, negative page normalization.
  - `AdminControllerTest`: paged activity response mapping and invalid-page normalization.
- Verified targeted suite: `OrderActivityServiceTest`, `AdminControllerTest` (26 tests passing).
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ADM-22`, `ACT-09`, and `ACT-10`.
- Fixed production `/dashboard` 500 (`failed to lazily initialize ... Order.orderItems`) by eager-loading order items for dashboard/list/urgent repository reads.
- Updated `OrderRepository` with `@EntityGraph` coverage for:
  - `findByCompanyIdAndOrderDateBetween`
  - `findByCompanyIdAndDeliveryDateLessThanEqual`
  - new `findByIdAndCompanyId`
  - new `findDetailedById`
- Updated `OrderService` to use `findDetailedById` in `patchOrder` and `getOrderById`, and added tenant-aware `getOrderByIdAndCompanyId`.
- Updated `OrderController` edit/duplicate flows to resolve orders via `getOrderByIdAndCompanyId` (tenant-safe and item-ready for form rendering).
- Added/updated regression coverage:
  - `OrderServiceTest`: patched lookup mock (`findDetailedById`) and added happy+edge tests for `getOrderByIdAndCompanyId`.
  - `OrderControllerTest`: edit/duplicate tests now assert tenant-scoped lookup behavior.
- Verified with targeted suite: `OrderServiceTest`, `OrderControllerTest`, `DashboardControllerTest` (34 tests passing).
- Updated `docs/testing/CONTROLLER_SERVICE_TEST_CASES.md` with `ORDC-11` and `ORS-15`.

# 2026-11-01 — Vendor Bulk Upload Phase 5
- Added focused parser tests for column mapping/blank-row handling and missing worksheet failure.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (12 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Phase 6A
- Added field-level validation results with original Excel row numbers, all field errors, and valid/invalid status. The upload response includes parsed, valid, and invalid totals; it performs no persistence.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (18 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Phase 6B
- Added file-level GSTIN/email/phone duplicate detection and tenant-scoped bulk repository lookups. Duplicate errors are merged with existing validation errors; no rows are persisted.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (27 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Phase 6B Duplicate Group Correction
- Changed in-file duplicate handling so every row in a normalized GSTIN/email/phone group is invalid and carries the full Excel row-number group in its field error.
- Added a generated 14-vendor workbook regression covering first and subsequent occurrences for all three identifiers, plus existing-tenant, cross-tenant, and Phase 6A error retention cases.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (28 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Phase 7
- Added modal preview rendering with summary counts, responsive row details, valid/invalid indicators, expandable field and duplicate errors, empty-result handling, loading state, and replacement on new file selection. Existing CSRF token/header and same-origin fetch behavior remain in use.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest,VendorControllerTest" test` passed (13 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Preview Layout
- Sized the upload dialog to 95vw/85vh, kept header/footer fixed, and isolated vertical/horizontal scrolling to the preview table with sticky headers and a 340px error column.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest,VendorControllerTest" test` passed (14 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Preview Layout Optimization
- Reorganized the modal into a desktop 75:25 upload/summary row with responsive stacking. Modal height now derives from rendered content and caps at 85vh; long previews scroll within the table area.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest,VendorControllerTest" test` passed (14 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Tenant Isolation Verification
- Added regression checks that client-supplied company IDs do not override the authenticated context, the bulk persistence path assigns that authenticated Company, and identifiers owned by another company do not trigger duplicate errors.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (36 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Production Hardening Phase 1
- Aligned the controller and multipart limits to configurable 5 MB/6 MB file/request bounds; added a configurable 1,000-row ceiling and controlled oversized-request response.
- Validated OOXML parsing, Vendor Data sheet/header structure, data presence, and supported cell types. Formula cells are rejected without evaluation; formatted numeric phone values avoid scientific notation and retain number-format padding.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (51 tests); `mvn -DskipTests compile` passed.

# 2026-11-01 — Vendor Bulk Upload Production Hardening Phase 2
- Normalize parsed vendor DTO values for bulk preview and registration, including company/contact casing, email/GSTIN, international phones, enum state names/codes, and line-break-preserving addresses. Duplicate lookups use the same normalized rows; registration continues to reparse and revalidate its uploaded workbook.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest" test` passed (55 tests); `mvn -DskipTests compile` passed.

- Vendor bulk upload production hardening phase 3: independent repository transactions are retained for row-level partial success; recoverable validation/integrity failures are recorded with controlled reasons after rollback, while unexpected persistence failures propagate to the controller's batch-level error handling.
- Added `VendorBulkUploadTransactionIntegrationTest` using H2 with a company-scoped unique email index to verify that successful rows commit before and after a failed row, the failed row rolls back, and API result counts and original Excel row numbers match persisted outcomes. No vendor identifier uniqueness constraints exist in the current Flyway schema; concurrent duplicate prevention remains subject to a data audit and future company-scoped constraints.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest,VendorBulkUploadTransactionIntegrationTest" test` — 57 tests passed; `mvn -DskipTests compile` pending.
- Vendor bulk upload production hardening phase 4: added database-backed idempotency claims unique by authenticated company/key and company/SHA-256 workbook fingerprint. Completed and failed responses replay; concurrent identical uploads and changed-content key reuse are handled without a second registration.
- The crash-recovery policy leaves unresolved `IN_PROGRESS` claims blocked indefinitely for manual reconciliation; no automatic takeover or retention cleanup is performed because per-row commits are not checkpointed with the claim. Migration V30 executed successfully inside a rolled-back transaction against the configured local PostgreSQL 18.4 database, and its syntax is also covered by H2 PostgreSQL mode.
- Verification: `mvn "-Dtest=VendorBulkUploadServiceTest,VendorControllerTest,VendorBulkUploadTransactionIntegrationTest,VendorBulkUploadPreviewTemplateTest" test` — 69 tests passed, 0 failures/errors; `mvn -DskipTests compile` — BUILD SUCCESS.

# 2026-11-01 — Vendor Bulk Upload Production Hardening Phase 5
- Added V31 audit metadata and vendor request/row correlation. Added company-owned request history/result/report endpoints, complete/error-only Excel report generation, and admin-only reconciliation fenced against in-flight row writes. Reconciliation does not replay registration and marks requests complete only when every planned valid row has verified persistence correlation.
- Retention policy is indefinite; no cleanup job exists. IN_PROGRESS and reconciliation-required records are retained for safe manual review. Cross-workbook vendor identifier races remain possible because the schema has no company-scoped identifier uniqueness constraints; adding them requires a separate existing-data audit.
- Verification: focused vendor bulk upload suite (`VendorBulkUploadServiceTest`, `VendorControllerTest`, `VendorBulkUploadTransactionIntegrationTest`, `VendorBulkUploadPreviewTemplateTest`) passed: 74 tests, 0 failures/errors. `mvn -DskipTests compile` passed. V30 and V31 SQL executed against local PostgreSQL 18.4 inside a transaction and rolled back successfully. `mvn test` ran 311 tests and failed with 11 failures and 25 errors in existing company/order/security/vendor-PO/PDF tests; bulk upload focused tests remained green.

# 2026-11-01 — Vendor Management Admin Tab and Registration Details
- Moved Recent Vendor Uploads and Unresolved Uploads out of the general vendor list and into a new Admin Dashboard Vendor Management tab, with its dashboard card placed after User Management and before Order Statistics. Added a persisted-result details modal with summary counts and all row-level outcomes.
- Fixed the blank details dialog by opening the vendor-list modal before fetching/rendering its persisted results, so modal height sizing runs against visible layout dimensions. Added template regression coverage and updated UI guidance.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest,VendorControllerTest" test` passed (28 tests, 0 failures/errors); `mvn -DskipTests compile` completed with BUILD SUCCESS.

# 2026-11-13 — Admin Dashboard Tile Layout and Vendor Upload Page
- Restored all six Admin Dashboard tiles directly below the heading and replaced tab navigation with direct navigation to the dedicated admin-only `/vendors/bulk-upload/management` page.
- Reused company-scoped upload history/details/report and admin-only unresolved/reconciliation APIs; history and unresolved requests load on page initialization, with existing modal rendering and CSRF handling retained.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest,VendorControllerTest" test` passed (29 tests, 0 failures/errors); `mvn -DskipTests compile` passed.

# 2026-11-13 — Vendor Management Navigation and Styling
- Added a User Management-style Back to Admin Panel action and aligned upload sections/tables with the shared unified card/table styles, including responsive spacing and action-column sizing.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest" test` passed (8 tests, 0 failures/errors), covering navigation, shared styles, and scoped responsive CSS.

# 2026-11-13 — Vendor Registration Details Text Encoding
- Replaced punctuation in JavaScript-generated upload summaries and empty-value placeholders with Unicode escapes, and static loading punctuation with HTML entities to prevent mojibake in the results modal.
- Verification: `mvn "-Dtest=VendorBulkUploadPreviewTemplateTest" test` passed (8 tests, 0 failures/errors); coverage asserts escaped punctuation and excludes the observed mojibake strings.

# 2026-11-13 — Re-enable Vendor PO and PDF Tests
- Removed the three explicit `@Disabled` annotations. Added isolated Brevo/owner/mail properties so the PDF integration context loads, normalized null PO item lists to empty lists for rendering, and completed the email-controller fixture with the persisted PO ID and tenant company.
- Verification: `mvn "-Dtest=VendorPdfServiceIntegrationTest,VendorPoControllerTest" test` passed (28 tests, 0 failures/errors/skips); `mvn test` passed (313 tests, 0 failures/errors/skips).
# Vendor PO Phase 0.1 — Immediate SENT Safety Guard (2026-11-13)

- Added a service guard that allows edits only for `DRAFT`; `SENT`, `APPROVED`, `REJECTED`, and `RECEIVED` are rejected before mutation/persistence.
- Removed the controller's post-update status reset and added a controlled form error path for service rejections.
- Added service tests for all enum non-DRAFT states and tenant-scoped not-found behavior, plus controller tests for success and rejected SENT editing.
- `mvn '-Dtest=VendorPoServiceTest,VendorPoControllerTest' test`: BUILD SUCCESS; 30 tests, 0 failures/errors/skips. Full suite not run. Maven logged an HTTP 401 for optional Flyway repository metadata; it did not prevent test execution.

# Vendor PO Phase 1 — Company Multiple Addresses (2026-11-13)

- Added Company Address entity, Company-scoped repository/service, ADMIN MVC management pages, address validation, default reassignment/deactivation rules, and initial dual-default records for new Company registration.
- Added V32 migration with legacy address/GSTIN/state backfill and PostgreSQL partial unique indexes for active Bill To and Ship To defaults.
- Added V33 optional Drug License Number storage, address activation that preserves metadata without changing defaults, explicit reassignment safeguards, and Company Details rendering from the authenticated tenant's active Bill To address.
- `mvn '-DcompanyAddressMigrationTest=true' '-Dtest=CompanyAddressServiceTest,CompanyAddressControllerTest,CompanyAddressMigrationPostgresTest,CompanyServiceTest,CompanyLifecycleWorkflowTest,VendorPoServiceTest,VendorPoControllerTest' test`: BUILD SUCCESS; 69 tests, 0 failures/errors/skips.
- `mvn '-DcompanyAddressMigrationTest=true' '-Dtest=CompanyAddressMigrationPostgresTest' test`: BUILD SUCCESS; isolated PostgreSQL schema migration/backfill assertions passed.
- Applied V32 to configured PostgreSQL 18.4 database from V31: 1 Company, 1 legacy address, zero Companies missing active default Bill To/Ship To, zero legacy field mismatches; Flyway current version V32.
- Dev-profile application startup against V32 passed Hibernate schema validation.
- At the Phase 1 milestone, `mvn test` passed 344 tests and Phase 2 PO address snapshots were still pending; see the later consolidated phases below for completion.

# Company Address Corrections (2026-11-13)

- Added address activation that preserves stored fields and leaves defaults untouched; default addresses require explicit replacement of every role before deactivation.
- Company Details now renders the active tenant Bill To address and uses its GSTIN with legacy Company GSTIN fallback. Optional Drug License Number is stored in additive V33 and exposed in address forms/list for future PO work only.
- `mvn '-Dtest=CompanyAddressServiceTest,CompanyAddressControllerTest,AdminControllerTest' test`: 53 tests, 0 failures/errors/skips.
- `mvn '-DcompanyAddressMigrationTest=true' '-Dtest=CompanyAddressMigrationPostgresTest' test`: 1 passed in an isolated PostgreSQL schema.
- Configured PostgreSQL reports Flyway V33, the new nullable column, one Company with two addresses, and no missing active defaults. One existing address-line mismatch with the Company legacy field remains; GSTIN/state match.
- `mvn test`: 351 tests, 0 failures/errors, 1 opt-in PostgreSQL migration test skipped. Manual browser QA was not run.

## Vendor PO consolidated remaining phases (2026-11-13)
- Implemented additive V34–V36 snapshot/commercial/revision/decimal migrations and Company-scoped PO settings, address snapshots, calculation service, revision workflow, and snapshot PDF path.
- `mvn '-Dtest=VendorPoServiceTest,VendorPoControllerTest,VendorPoCalculationServiceTest,VendorPdfServiceIntegrationTest,VendorPdfServiceSnapshotTest,VendorPoSettingsServiceTest,CompanyAddressServiceTest,CompanyAddressControllerTest,AdminControllerTest' test`: 107 passed, 0 failures/errors/skips.
- `mvn test`: 363 tests, 0 failures/errors, 2 opt-in PostgreSQL migration tests skipped.
- `mvn '-DvendorPoMigrationTest=true' '-Dtest=VendorPoMigrationPostgresTest' test`: 1 passed; V34–V36 ran against and cleaned up an isolated PostgreSQL schema. The configured public schema remains at V33.
- PDF tests verify snapshot context and PDF bytes; browser/manual QA remains unrun.

## Vendor PO numeric schema validation correction (2026-11-13)
- Fixed Hibernate startup validation mismatch where V35 `quantity NUMERIC(12,3)` was mapped as Java `Double`/FLOAT. `VendorPoItem.quantity` and form binding now use `BigDecimal`; a compatibility setter converts legacy Double callers at scale 3.
- Focused PO/PDF/settings tests: 54 passed, 0 failures/errors/skips. Full suite: 363 tests, 0 failures/errors, 2 opt-in migration tests skipped.
- Isolated V34–V36 PostgreSQL migration test passed and now asserts `pg_typeof(quantity) = numeric`.

# 2026-11-19 — Vendor PO PDF Indian Financial Formatting
- Centralized PDF display formatting in `IndianMoneyFormatter` using `BigDecimal`, half-up two-decimal rounding, and Indian digit grouping; applied it to item rate/GST/amount and saved PO summary snapshots.
- Updated the Vendor PO PDF item table widths, numeric alignment and separators; product descriptions wrap in their cell and summary amounts use a fixed right-aligned column.
- Kept GST calculations in `VendorPoCalculationService`; extended amount-in-words handling to safely preserve negative sign and route the legacy double API through BigDecimal.
- Added formatter/words tests and rendered-PDF text extraction coverage. The PDF integration test writes a review sample and first-page PNG to `output/pdf/`.
- Validation: `mvn "-Dtest=VendorPdfServiceIntegrationTest,VendorPdfServiceSnapshotTest,IndianMoneyFormatterTest,NumberToWordsUtilTest" test` passed: 20 tests, 0 failures/errors/skips. Generated PDF and PNG visually inspected; quantity/rate separation adjusted after initial review. Full repository suite and browser QA were not run.
- Follow-up fixture correction: added 18% GST to the large sample item and asserted that the extracted row pairs GST% `18` with GST Amt `18,00,00,000.00`. `VendorPdfServiceIntegrationTest#generatedPdf_keepsLargeFinancialValuesAndLongNamesReadable` passed; regenerated sample inspected.
# 2026-11-24 — Vendor PO list pagination presentation
- Corrected parent-page delegated pagination handling for the AJAX PO list; documented regression coverage in `vendor-po-redesign-TESTING.md`.
- Automated tests: Not run (template JavaScript-only change; user did not request test execution). Manual browser regression: Not run.

# 2026-11-24 — Vendor PO serial-number continuation
- PO row serials now use the Spring Data page offset, page size, and within-page row index; page 2 continues from page 1.
- Automated tests and manual browser QA: Not run; implementation is a Thymeleaf expression-only change.

# 2026-11-24 — Vendor, Order, and Client list serial-number continuation
- Updated each list template to add its page offset to the row index, so serial numbers continue on pages after the first.
- Automated tests and manual browser QA: Not run; implementation is template-only.

# 2026-11-24 — Tenant-wide Vendor PO search
- Search now runs server-side across all current POs in the authenticated Company before pagination and matches PO number, vendor, or product.
- Added service tests for normalized search delegation and blank-search fallback. Automated tests and manual browser QA were not run.

# 2026-12-04 — Order line GST price binding
- Corrected MVC form binding for submitted pre-GST unit prices and made legacy edit reconstruction use the selected Product GST percentage.
- Focused automated tests and authenticated browser validation: Not run in this turn. Manual scenarios are documented in docs/branches/db_optimize-TESTING.md.
# Order Product price binding (2026-12-05)
- Added focused controller, service, and template/entity coverage for submitted pre-GST pricing, 5% inclusive totals, edit binding, legacy reconstruction, zero/missing GST, changed Product GST, and foreign-Company Product rejection.
- Execution: 53 focused tests passed (0 failures, 0 errors, 0 skipped) using `-Dmaven.repo.local=C:\Users\mishr\.m2\repository`; the exact command without the override fails before compilation because `C:\.m2\repository` is not writable. A Flyway metadata 401 was non-fatal.

# Phase 3.3 — Dashboard shared company name
- **Intent:** Remove DashboardController's duplicate CompanyService lookup used only for `companyName`; global advice already populates it from the authenticated User's Company, and the dashboard includes the shared navbar.
- **Documentation/tests planned:** Dashboard controller and template/global-attribute focused tests, branch testing guide, optimization playbook, architecture rules/overview, and this progress record.
- **Execution:** `mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=DashboardControllerTest,GlobalModelAttributesTest" test` — Pass, 6 tests, 0 failures/errors/skips. Source review confirms one explicit CompanyService/CompanyRepository lookup path removed from DashboardController; runtime SQL and Neon transfer not measured.
# Playwright E2E Foundation — Phase 1 (2026-12-06)

- Implemented an opt-in Maven `e2e` profile with test-scoped Playwright Java and Failsafe pattern `*E2EIT.java`.
- Added test-only E2E configuration, pre-refresh loopback/profile/port/database guard, and test transport that prevents Brevo WebClient network calls.
- Added Chromium authentication smoke tests and negative guard checks. They require local PostgreSQL `order_manager_e2e`, E2E-specific credentials, and Playwright Chromium.
- Existing test suite: **Pass**, 410 tests, 0 failures/errors, 3 skipped across 57 suites (`mvn test`).
- E2E source compilation and dependency resolution: **Pass**. Six E2E database guard acceptance/rejection tests: **Pass** (`mvn -Pe2e -Dit.test=E2EDatabaseGuardE2EIT verify`).
- Chromium installation and launch: **Pass**. Manual browser diagnostics produced `target/e2e-artifacts/manual-smoke.png` and `manual-smoke.zip`.
- Historical authentication attempt: **Blocked** because `E2E_DB_USERNAME` and `E2E_DB_PASSWORD` were not configured in that execution. It was superseded by the successful Phase 1 validation summarized below.
- See [`../branches/playwright_e2e-TESTING.md`](../branches/playwright_e2e-TESTING.md) for setup, scenarios, and final evidence.

# 2026-12-06 � Tenant-scoped edit form lookups
- Closed direct-ID cross-tenant disclosure in Client, Product, and Vendor edit-form GET handlers by resolving the authenticated Company and querying through company-scoped service lookups.
- Added owned/foreign controller regressions and scoped service lookup tests; user-facing edit form behavior and safe collection redirects are retained.
- Historical note: validation results were pending when this entry was first written; later focused, standard, and guarded E2E results are recorded below.

## Historical security-fix validation attempt � browser result superseded below � 2026-12-06
- Focused Client/Product/Vendor controller and service suite: **Pass**, 55 tests, 0 failures, 0 errors, 0 skipped (`mvn -s target/maven-settings-e2e.xml "-Dformatter.skip=true" "-Dtest=ClientControllerTest,ClientServiceTest,ProductControllerTest,VendorControllerTest,VendorServiceTest" test`).
- Standard Maven suite: **Pass**, 420 tests, 0 failures, 0 errors, 3 skipped (`mvn -s target/maven-settings-e2e.xml "-Dformatter.skip=true" test`).
- Guarded E2E profile: **Blocked**, dedicated E2E credentials are unset. The E2E database guard suite passed 6/6. Authentication E2E ran 5 test cases with 5 context-start errors before browser tests; the focused tenant edit E2E class ran 3 cases with 3 context-start errors. Spring attempted local PostgreSQL authentication as the unresolved literal `${E2E_DB_USERNAME}` and PostgreSQL rejected it before Flyway could acquire a connection. No test fixture SQL ran, and no database data/schema was changed. Set valid E2E-only credentials before rerunning.
- E2E screenshots/traces: Not produced because Spring context startup failed before any browser test method ran.
- Formatter: Maven reported `Formatting is skipped` in all runs (`-Dformatter.skip=true`); existing dirty `OrderController.java` content was preserved.

## Historical E2E baseline before Phase 2 � superseded
- Reported `mvn -Pe2e verify`: **BUILD SUCCESS**, authentication 5 passed, database safety guard 6 passed, tenant edit lookup security 3 passed; 14 total passed, 0 failures, 0 errors, 0 skipped.
- This supersedes the earlier credential-blocked attempt recorded above. The latest run confirms the browser cases for owned and foreign direct Client, Product, and Vendor edit URLs passed.
- The current shell environment does not provide `E2E_DB_USERNAME` or `E2E_DB_PASSWORD`; keep Phase 2 E2E execution gated on those values and the database guard.

# Historical Phase 2 implementation and validation attempt � superseded by final results below
- Added `CoreModulesReadOnlyE2EIT`: two populated tenants with USER/ADMIN accounts and a third empty tenant; 11 tenant-owned current records per core list plus historical orders; unique synthetic data only.
- Browser scenarios cover dashboard/list navigation, Dashboard order search, Orders date filter, server search and pagination for Orders/Products/Clients/Vendors, empty states, tenant visibility on both page boundaries and searches, foreign Order direct URL behavior, and USER/ADMIN access differences. Existing direct Client/Product/Vendor edit URL security tests remain in the E2E suite.
- Source inspection confirmed no separate read-only detail routes for these modules. Dashboard's Order Details modal depends on a CDN Bootstrap bundle blocked by the test network barrier; product Order links lead to edit forms. Both are deferred under the read-only/no-external-network boundary.
- Phase 2 test sources compile successfully. Guard suite: 6 passed. Standard suite: 420 passed, 0 failures/errors, 3 skipped.
- Historical Phase 2 attempt: focused and complete E2E verification were **Blocked/not run** because that shell had no `E2E_DB_USERNAME` or `E2E_DB_PASSWORD`. No other database was used. This attempt was superseded by the successful Phase 2 validation below.
- Exact Phase 2 validation commands: `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dformatter.skip=true" -DskipTests test-compile` � Pass; `mvn -s target/maven-settings-e2e.xml -Pe2e "-Dit.test=E2EDatabaseGuardE2EIT" "-Dformatter.skip=true" verify` � Pass, 6/6; `mvn -s target/maven-settings-e2e.xml "-Dformatter.skip=true" test` � Pass, 420 tests, 0 failures/errors, 3 skipped.
- Focused and complete Phase 2 browser Maven commands were not started because the current process has no dedicated E2E credentials; no database connection was attempted during Phase 2 validation.

# Phase 2 Playwright completion and open findings (2026-12-06)
- Latest completed focused Core Modules browser run: **4 passed, 0 failures, 0 errors, 0 skipped**; the corrected form-scoped visible search locator executed.
- Latest complete `mvn -Pe2e verify`: **18 passed, 0 failures, 0 errors, 0 skipped** (Authentication 5, Core Modules 4, database guard 6, tenant edit security 3).
- Latest standard `mvn test`: **420 passed, 0 failures, 0 errors, 3 skipped**.
- The Core Modules report logged an open generic error-response defect: `GlobalExceptionHandler.handleGeneric` response serialization fails for its `LocalDateTime` timestamp. The report does not identify the original request URI or exception. No application fix was made during the investigation.
- The Core Modules report also logged 11 Hibernate collection-fetch pagination warnings. Relevant paginated queries are `OrderRepository.findByCompanyId(Long, Pageable)`, `searchOrders(...)`, and `findByCompanyIdAndOrderDateBetween(..., Pageable)`, with `orderItems` and `orderItems.product` fetched. Hibernate applies pagination in memory. No query behavior was changed during the investigation.
- Both findings are documented and remain open for separate review. Phase 2 implementation and validation are complete; warnings were not hidden or suppressed.


## Final Playwright Phase 1/2 validation summary � 2026-12-06
- Phase 1: authentication **5 passed**, database guard **6 passed**, combined E2E **11 passed**, 0 failures/errors/skips; standard suite **410 passed**, 0 failures/errors, 3 skipped.
- Phase 2: focused Core Modules **4 passed**, combined E2E **18 passed**, 0 failures/errors/skips; standard suite **420 passed**, 0 failures/errors, 3 skipped.
- git diff --check: **Pass**.
- Results above are previously reported. No tests were rerun during this documentation update.

# Dashboard and Orders filtering validation (2026-12-13)
- Focused suite passed: `OrderControllerTest` 20/20, `OrderServiceTest` 31/31, `DashboardControllerTest` 5/5, `DashboardOrderProjectionRepositoryTest` 3/3; 59 passed, 0 failed/errors/skipped.
- Exact command: `mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' '-Dformatter.skip=true' '-Dtest=OrderControllerTest,OrderServiceTest,DashboardControllerTest,DashboardOrderProjectionRepositoryTest' test`.
- PostgreSQL V40 migration/backfill test: not run (no disposable PostgreSQL target available); browser navigation state checks: not run.

# Dashboard and Orders review fixes (2026-12-15)
- Focused suite passed: `OrderControllerTest` 22/22, `OrderServiceTest` 31/31, `DashboardControllerTest` 5/5, `DashboardOrderProjectionRepositoryTest` 3/3; total 61 passed, 0 failures/errors/skips.
- Exact command: `mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' '-Dformatter.skip=true' '-Dtest=OrderControllerTest,OrderServiceTest,DashboardControllerTest,DashboardOrderProjectionRepositoryTest' test`.
- Added Dashboard backend-default reset assertions, Orders invalid-filter fallback assertions, and Orders reset-search-preservation template assertions.
- V40 was not changed or run. Historical `activity_at` timezone semantics are unverified. Disposable PostgreSQL procedure and fixture script: `docs/testing/V40_POSTGRES_VALIDATION.md`, `docs/testing/v40-fixtures.sql`.

# Dashboard filter navigation Playwright regression (2026-12-16)
- Reproduced before the fix: the custom Dashboard query returned the correct single historic order, but `orders-dashboard-filters` was null; Clients/Vendors navigation returned to `/dashboard` without query parameters and showed the backend default date inputs. Orders state was also absent from session storage.
- Root cause: the shared persistence script was outside the `<nav th:fragment="unified-navbar">` root. Thymeleaf replaced the nav element only, omitting the sibling script from rendered pages.
- Fix: moved the existing script inside the selected navbar fragment. No new state store or V40 change.
- Playwright verification passed: 1 test, 0 failures/errors/skips. It verifies Clients and Vendors round trips, input values, displayed order, refresh, Orders filter round trip, distinct session keys, and Dashboard reset.
- Exact command: `mvn '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#dashboardCustomRange_survivesClientsVendorsRefreshAndIndependentOrdersFilters' '-Dspring.jpa.open-in-view=true' '-Dformatter.skip=true' verify`.
- The temporary `spring.jpa.open-in-view=true` test property bypasses an existing E2E-profile Orders template `LazyInitializationException` caused by `open-in-view=false`. No application or E2E properties file was changed. Running this route test without the override fails on `/orders` before its persistence assertions complete.
- V40 remains unchanged and unapplied; its timezone evidence prerequisite remains outstanding.

# Orders E2E coverage and malformed dates (2026-12-16)
- Reviewed `order-manager_2026-12-16.zip` against the working Orders controller, repository, template, and E2E test source. The ZIP confirms malformed `LocalDate.parse` calls occur before the existing fallback; the ordering and pagination query logic already matches the requested behavior.
- Fixed malformed date handling only: parse errors now enter the existing controller fallback and clear dates and search before the all-history query. No repository/service redesign, V40 edit, OSIV configuration change, or EntityGraph collection fetching.
- Added Playwright coverage for Orders -> Clients/Vendors -> Orders, refresh, active filter controls/results, page-two date/search URL retention with 11 matching rows, stable `createdAt DESC NULLS LAST, id DESC` including equal/NULL timestamps, and malformed date fallback.
- Focused Orders E2E: **2 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination+ordersCreationOrderingAndMalformedDates_areStableAndHandled' '-Dspring.jpa.open-in-view=true' '-Dformatter.skip=true' verify`.
- Focused `OrderControllerTest`: **23 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o '-Dtest=OrderControllerTest' '-Dformatter.skip=true' test`.
- Full class attempt (`-Dit.test=CoreModulesReadOnlyE2EIT`) ran 7 tests and failed two USER/ADMIN module-list row-count expectations (expected 10; observed 0 and 8) plus an initially ambiguous page-two selector. The selector was corrected and the focused two-test command passes afterward; the broader class was not rerun.
- Both focused E2E commands used only the test-time `-Dspring.jpa.open-in-view=true` override; application and E2E profile configuration were not changed. V40 remains unchanged.

# Orders Created On display (2026-12-16)
- Confirmed the Orders list response is currently `Page<Order>` (no dedicated list DTO/projection). `createdAt` is already selected as a scalar with each paginated row; the template now displays that field without an added repository query, entity lookup, or association fetch.
- Added a Created On table column using `dd MMM yyyy HH:mm`, matching existing application timestamp formatting for `OffsetDateTime`. The persisted `Order.createdAt` uses UTC; NULL legacy values render as `—`. The existing Order Date markup is unchanged. A muted “Newest first” cue appears below the Created On header.
- Added controller template assertions and E2E assertions for non-NULL timestamp values, equal timestamps, and NULL values.
- Controller/service tests: **55 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o '-Dtest=OrderControllerTest,OrderServiceTest' '-Dformatter.skip=true' test`.
- Focused Orders E2E: **2 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination+ordersCreationOrderingAndMalformedDates_areStableAndHandled' '-Dspring.jpa.open-in-view=true' '-Dformatter.skip=true' verify`.
- No README change was needed for this small Orders table display detail. No migration, repository/service code, Dashboard behavior, or OSIV settings changed.

# Orders Created On IST display (2026-12-16)
- Added `app.display.time-zone=${APP_DISPLAY_TIME_ZONE:Asia/Kolkata}` as the single configurable display-zone setting. `OrderCreatedAtDisplayFormatter` converts the existing UTC `OffsetDateTime` using `atZoneSameInstant` and explicit English formatting (`dd MMM yyyy, HH:mm 'IST'`); NULL returns `—`.
- The template uses the formatter bean; its client-side sort value remains epoch milliseconds from the original instant. Repository queries, UTC ordering, pagination, filters, tenant isolation, and Dashboard behavior were not changed. V40 and database timestamps were not changed.
- Formatter/controller/service suite: **58 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o '-Dtest=OrderCreatedAtDisplayFormatterTest,OrderControllerTest,OrderServiceTest' '-Dformatter.skip=true' test`.
- Focused E2E: **1 passed, 0 failed/errors/skipped**. Command: `mvn '-Daether.syncContext.named.factory=noop' '-Dmaven.repo.local=C:\Users\mishr\.m2\repository' -o -Pe2e '-Dit.test=CoreModulesReadOnlyE2EIT#ordersCreationOrderingAndMalformedDates_areStableAndHandled' '-Dspring.jpa.open-in-view=true' '-Duser.timezone=America/New_York' '-Dformatter.skip=true' verify`. It verifies UTC-sorted rows, timestamps rendered in IST across a date boundary, and NULL dashes with the JVM timezone set to New York.
- `git diff --check`: passed. README unchanged; this display-only setting and behavior are documented in the branch guide and UI/backend rules.

# Core module tenant list E2E assertion correction (2026-12-16)
- Investigated `CoreModulesReadOnlyE2EIT.userTenant_readsOnlyOwnCoreModuleData` using the current source and actual rendered Orders table. The original failure at `assertModuleList` line 490 was the assertion for `ITEM 1 [2]`: page one displayed `ITEM 4 [2]` and `ITEM 3 [2]` under `createdAt DESC`; `ITEM 1/2` were on page two. The historic fixture is inserted last, so its recent `createdAt` places it first despite its older `orderDate`.
- Updated only E2E assertions: verify each item summary on its actual page; expect two Orders on page two because there are 12 total (11 generated + 1 historic); check redirected URL pathname rather than exact URL because Orders restores the USER's saved query. Foreign tenant marker assertions and USER delete-button authorization assertions remain in place.
- Exact command: `mvn -o -s target/maven-settings-e2e.xml -Pe2e '-Dformatter.skip=true' '-Dit.test=CoreModulesReadOnlyE2EIT#userTenant_readsOnlyOwnCoreModuleData' verify` — **Pass**, 1 test, 0 failures/errors/skips.
- No application code, tenant queries, or Orders template changed. The test log included an exception-handler JSON serialization warning while handling the denied foreign order, but the page redirected and the foreign order marker remained absent.

## Vendor PO Company Header Address validation results (2026-12-16)
- Focused Maven command `mvn -o -s target/maven-settings-e2e.xml '-Dformatter.skip=true' '-Dtest=VendorPoServiceTest,VendorPdfServiceSnapshotTest,VendorPdfServiceIntegrationTest,CompanyServiceTest,AdminControllerTest' test`: **Pass**, 83 tests, 0 failures/errors/skips. Covers Company edit binding/service persistence, independent create/update/revision snapshots, and first-page/Terms PDF output with Bill To/Ship To rendering.
- Revision preservation rerun `mvn -o -s target/maven-settings-e2e.xml '-Dformatter.skip=true' '-Dtest=VendorPoServiceTest' test`: **Pass**, 27 tests, 0 failures/errors/skips, including preservation of source issued PDF bytes.
- Migration command `DB_URL=jdbc:postgresql://127.0.0.1:5432/order_manager_e2e DB_USERNAME=order_manager_e2e_user DB_PASSWORD=(configured) mvn -o -s target/maven-settings-e2e.xml '-Dformatter.skip=true' '-DvendorPoMigrationTest=true' '-Dtest=VendorPoMigrationPostgresTest' test`: **Pass**, 2 tests, 0 failures/errors/skips. The V41-specific scenario used a temporary schema and confirmed draft-only backfill and unchanged issued PDF/Bill To/Ship To values.
- No README change applies. Company edit and CompanyAddress management screens were not changed.
# Global exception JSON timestamp serialization (2026-12-20)
- Replaced Java-time objects in `GlobalExceptionHandler` JSON error maps with ISO-8601 UTC strings, independent of Jackson Java-time module registration.
- Added a generic handler regression test that serializes the body with plain Jackson and asserts HTTP 500, expected fields, and hidden exception/path details.
- Historical Core Modules report records a serialization warning but does not identify the triggering request or exception; the source snapshot does not provide enough evidence to reconstruct it.
- Runtime verification: `GlobalExceptionHandlerTest` passed (2/2) using the workspace-local Maven repository in offline mode. `VendorControllerTest` and `VendorPoControllerTest` passed (41/41). Full Surefire run completed with 456 tests, 1 failure, 1 error, and 4 skipped; the two failing Order tests (`OrderControllerTest.ordersTemplate_displaysCreatedOnAndNullFallback`, `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields`) match previously recorded failures and are outside this change. The generic handler test passed in the full run.
- Maven's default `C:\.m2\repository` and the user cache lock were inaccessible to the sandbox process. Used the existing `target/maven-repository` with `target/maven-settings-e2e.xml`; no repository was cleared and no application dependency changed.

# Hibernate Orders pagination audit (2026-12-20)
- Starting branch/HEAD: `pagination-audit` / `47e88fdfdaf3499ffde079dcff310f260bb3405f`. Existing local edits to `application-dev.properties`, `application-e2e.properties`, and an untracked ZIP were preserved.
- Baseline focused run: 59 tests; the service test errored because it mocked an obsolete repository method, the controller test failed on a stale template assertion, and dashboard projection tests passed 3/3.
- Corrected `OrderServiceTest` to exercise `findOrdersByCompanyAndDateRange`, assert its company/date/page arguments, confirm only page IDs are batched, verify mapping/fallback, and cover an empty page. Updated stale current-template assertions.
- Added `OrderListPaginationRepositoryTest` with two tenants, all four active list predicates, cross-tenant checks, SQL capture, query counts, current-page-only batch IDs, deterministic ordering and page boundaries. Test-only Hibernate `fail_on_pagination_over_collection_fetch` was enabled.
- Focused verification: **63 passed, 0 failed/errors/skipped** (`OrderServiceTest`, `OrderControllerTest`, `OrderListPaginationRepositoryTest`, `DashboardOrderProjectionRepositoryTest`). Captured H2 SQL used `offset ? rows fetch first ? rows only`; the batch item query used `order_id in (...)`. Full page cases used page + count + batch statements; Spring Data inferred totals for some partial pages and skipped the count query as expected.
- Full Maven suite: **460 tests, 0 failures, 0 errors, 4 skipped**. Command: `mvn --% -o -s target/maven-settings-e2e.xml -Dformatter.skip=true test`.
- Initial E2E attempts appeared stalled during slow Spring startup and fixture setup; these attempts were superseded by the completed PostgreSQL runtime verification below. The historical 11 `HHH90003004` warnings remain historical evidence.
- No production dependencies/configuration or pagination semantics changed. The legacy paged date-range method remains but its collection graph was narrowed to to-one associations. README update not applicable. See paired branch record and test guide for repository method audit.
- Final PostgreSQL runtime verification: **Pass**, command `mvn -o -s target/maven-settings-e2e.xml -Pe2e -Dformatter.skip=true -Dit.test=CoreModulesReadOnlyE2EIT#ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination+ordersCreationOrderingAndMalformedDates_areStableAndHandled -Dlogging.level.org.hibernate.SQL=DEBUG -Dlogging.level.org.hibernate.orm.query=DEBUG verify`. Failsafe report: 2 tests, 0 failures/errors/skips. The test scenarios exercised the all-history/unfiltered fallback, search-only, date-only, combined search/date, and multiple-page paths.
- Fresh runtime log: `target/p2-postgres-orders-e2e-final.log` (SQL and Hibernate query diagnostics). `HHH90003004` matches: **0**. Page SQL contained PostgreSQL `offset … fetch first … rows only`; item summaries used one `order_items … order_id in (…)` query over current-page IDs. No warning was attributable to any repository method in this run. The earlier delay was slow Spring context/fixture initialization, not a PostgreSQL connection failure; the process established two PostgreSQL connections and the Playwright scenarios completed.
