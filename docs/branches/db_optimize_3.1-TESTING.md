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
