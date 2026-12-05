# Branch Testing Guide: `db_optimize_3.1`

## Objective and environment
Validate tenant-safe Order create/edit Product binding, submitted pre-GST prices, inclusive totals, and legacy edit reconstruction. Java 17/Maven; automated tests require the repository's configured dependencies. No production database, email, PDF, or migration applies.

## Data and roles
Use two Company fixtures, each with one Product. Authenticate as a tenant user from Company A. Submit Product IDs only; no Company ID is accepted from the form.

## Scenarios
- **ORD-01 Create, 5% GST:** Submit a Company A Product, quantity 2, pre-GST unit price 100. Expect stored base 100 and total 210 inclusive of GST.
- **ORD-02 Edit price:** Edit a tenant order with submitted pre-GST unit price 42.50. Expect the submitted value retained and total recalculated using current Product GST.
- **ORD-03 Legacy reopen:** Reopen a row without stored pre-GST price and unit price 105 with Product GST 5%. Expect reconstructed base 100 and line total 105 per unit.
- **ORD-04 Zero/missing GST:** Reopen legacy inclusive price 80 with zero or absent GST. Expect base and inclusive fallback 80 without tax reapplied.
- **ORD-05 Forged Product:** Submit Company B Product ID while authenticated as Company A. Expect form validation error and no order save.
- **ORD-06 Changed GST:** Reconstruct legacy unit price 105 after Product GST changes from 5% to 10%. Expect base 95.45 from current rate; the historical rate is unavailable because OrderItem does not snapshot it.

## Regression and database checks
Preserve order audit snapshot behavior, tenant association, date validation, and status updates. No schema migration applies. PDF/export/email checks are not applicable.

## Execution and results
Run `mvn "-Dtest=OrderControllerTest,OrderServiceTest,OrderFormTemplateTest" test`, then `git diff --check`.

| Area | Status | Evidence |
|---|---|---|
| Focused Maven tests | Pass (2026-12-05) | 53 tests, 0 failures, 0 errors, 0 skipped; used existing user cache via `-Dmaven.repo.local` after default cache path failed. A Flyway metadata 401 was non-fatal. |
| `git diff --check` | Pass (2026-12-05) | No whitespace errors; Git emitted only CRLF normalization warnings, including on pre-existing user changes. |

**Overall:** Pass for focused automated tests. The exact command without a local-repository override still fails before compilation because Maven defaults to unwritable `C:\.m2\repository` in this environment.

## Phase 3.3 — Dashboard shared company name

### Scenarios
- Verify DashboardController does not set `companyName` or call CompanyService for the navbar-only label.
- Verify `GlobalModelAttributes` still populates `companyName` from the authenticated User's Company.
- Verify the dashboard includes the shared navbar fragment and that fragment renders `companyName`.
- Verify tenant-scoped dashboard orders, current user/payment reminder behavior, urgent notices, and date defaults remain covered.

### Results
- Focused command: `mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=DashboardControllerTest,GlobalModelAttributesTest" test` — Pass, 6 tests, 0 failures, 0 errors, 0 skipped.
- Source-level query evidence: one explicit CompanyService lookup (delegating to `CompanyRepository.findById`) was removed from DashboardController. Order/payment tenant scoping remains.
- Runtime SQL/query-count capture and Neon transfer measurement: Not performed.
- `git diff --check`: Pass; no whitespace errors. Git printed only the line-ending normalization warning for the pre-existing local `application-dev.properties` change.

## Phase 4.2 — Vendor PO initial request

### Automated check
- `VendorListRequestFlowTemplateTest` checks that `shown.bs.tab` still loads page zero and the `#vendor-po` handler only activates the tab and updates header buttons.

### Browser verification procedure
1. Open DevTools **Network**, enable **Preserve log**, and filter for `list-ajax`.
2. Open `/vendors` without a hash. Expect zero `GET /vendor/pos/list-ajax` requests before selecting Vendor PO.
3. Select Vendor PO. Expect one `GET /vendor/pos/list-ajax?page=0`; confirm the spinner appears while it loads and is replaced by the fragment.
4. Open `/vendors#vendor-po` directly in a fresh navigation. Expect exactly one initial `GET /vendor/pos/list-ajax?page=0`; confirm the tab and Vendor PO header controls are active.
5. Switch to the Vendor tab and back. Expect one new page-zero GET on tab revisit, preserving the existing refresh behavior.
6. Search for a PO number/vendor/product with Enter, then separately with the search button. Each action should make one page-zero GET with the encoded `search` parameter. Clear search should make one page-zero GET without `search`.
7. Navigate to another page. Expect one GET with that page index and the current search parameter preserved; confirm results and pagination update.
8. If practical, simulate a failed endpoint response and confirm the existing error message appears; restore availability and reload to confirm successful rendering.

### Phase 4.2 results
- Template source test: Pass, 1 test, 0 failures/errors/skips (`mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=VendorListRequestFlowTemplateTest" test`).
- Browser Network verification: Not performed here; use the procedure above to verify actual request counts and visual state.

## Phase 4.3 — Terms & Conditions settings cache

### Automated check
- `VendorPoTermsCacheTemplateTest` checks for page-memory cache and in-flight request reuse, retryable failure flow, no persistent browser storage, and cache replacement only after a successful save response.

### Browser Network verification procedure
1. Open `/vendors#vendor-po`, open DevTools **Network**, enable **Preserve log**, and filter for `terms-conditions`.
2. Open the Terms & Conditions modal for the first time. Expect exactly one `GET /vendor/pos/terms-conditions`; verify terms and enabled state appear.
3. Close and reopen the modal twice. Expect no additional GETs and the same saved values displayed.
4. With Network request blocking or a temporary failed response, make the first GET fail. Confirm the existing console error and fallback form behavior. Remove the failure and reopen: expect one retry GET and successful data rendering. Failed responses must not become cached.
5. Throttle the first GET, open and close/reopen rapidly before it resolves. Expect only one in-flight GET; after it resolves, only the latest modal opening should render the form.
6. Change enabled state and terms, save successfully, then close and reopen. Expect no new GET; the values shown should match the successfully submitted values.
7. Change the values again and force the POST save to fail. Reopen the modal. Expect no extra GET and the last successfully saved values, proving the failed save did not replace the cache.

### Phase 4.3 results
- Focused template tests: Pass, 2 tests, 0 failures/errors/skips (`mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=VendorListRequestFlowTemplateTest,VendorPoTermsCacheTemplateTest" test`).
- Browser Network verification: Not performed here; use the procedure above for runtime request and modal behavior.
