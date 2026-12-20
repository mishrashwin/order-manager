# Branch Testing Guide: GlobalExceptionHandler JSON serialization reliability

## Feature overview and testing objective
Verify generic HTTP 500 error JSON serializes with plain Jackson, contains the expected public fields, and excludes exception details and request paths.

## Preconditions and test environment
- **Application/build:** Current `main` checkout; Java 17.0.19 and Maven 3.10.0. Maven's default local repository resolves to inaccessible `C:\.m2\repository` in this sandbox.
- **Environment/profile:** Unit tests; no running application or database required.
- **Services/configuration:** No external services or custom Jackson modules required.
- **Preconditions:** Project dependencies resolved.

## Required test data
A synthetic exception containing recognizable private SQL and schema text.

## User roles and permissions
Not applicable; direct handler unit test without authentication or tenant data.

## Test scenarios

### Positive test cases
#### GEH-01 — Generic HTTP 500 body serializes with plain Jackson
1. Run `mvn --% -o -s target/maven-settings-e2e.xml -Dformatter.skip=true -Dtest=GlobalExceptionHandlerTest test` from PowerShell (or the equivalent command in another shell).
2. Confirm the generic failure test invokes `writeValueAsString()` and parses the serialized JSON.

**Expected result:** Serialization succeeds without Java-time module registration. HTTP status is 500; JSON has a parseable textual timestamp, numeric status 500, `Internal Server Error`, and the existing generic message.

### Negative validation scenarios
#### GEH-02 — Exception details and request path are hidden
1. Exercise the generic handler with an exception containing SQL and schema details.
2. Inspect the serialized JSON assertions.

**Expected result:** No private exception text, exception class name, stack/cause details, or `path` field appears in the response.

#### GEH-03 — Other timestamp-bearing response maps are serialization-safe
1. Review the order-not-found and non-vendor upload-size response construction.

**Expected result:** Timestamp values are strings, not Java-time objects. Dedicated HTTP serialization coverage can be added if those paths change.

### Authorization and tenant-isolation tests
Not applicable; no authorization or tenant-scoped behavior changed.

### Regression tests
- [x] Run all `GlobalExceptionHandlerTest` cases, including persistence-failure redirect feedback.
- [x] Run the full Maven Surefire suite; record unrelated failures below.
- [ ] Re-run the historical Core Modules E2E scenario if its setup is available.

### Database and migration verification
Not applicable; no schema or migration changes.

### PDF, export, and email checks
Not applicable; no PDF, export, or email behavior changed.

## Defect recording guidance
Record the scenario, Java/Maven versions, exact command, and serialization failure details with sensitive data removed.

## Test execution checklist
- [x] Focused regression test executed.
- [x] Full suite executed; unrelated existing Order failures recorded.
- [x] Authorization and tenant isolation marked not applicable.
- [x] Database/migration and PDF/export/email checks marked not applicable.
- [x] Results below updated to actual outcomes.

## Test results
| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| GEH-01 / GEH-02 focused test | Pass | Codex / 2026-12-20 | `mvn -o -s target/maven-settings-e2e.xml -Dtest=GlobalExceptionHandlerTest test`; 2 passed, 0 failures/errors/skips. Plain Jackson wrote and parsed the JSON; the test parsed the timestamp with `Instant.parse`. |
| Related controller tests | Pass | Codex / 2026-12-20 | `VendorControllerTest,VendorPoControllerTest`; 41 passed, 0 failures/errors/skips, including controlled upload-size response and PO persistence failure feedback. |
| Full Surefire suite | Fail (unrelated pre-existing failures) | Codex / 2026-12-20 | 456 tests, 1 failure, 1 error, 4 skipped. Existing `OrderControllerTest.ordersTemplate_displaysCreatedOnAndNullFallback` assertion and `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields` null-page error match the two failures previously recorded in the session-expiry testing guide. `GlobalExceptionHandlerTest` passed in the full run. |

**Overall status:** Focused and related controller tests pass; full suite has two unrelated, previously recorded Order test failures.

**Blockers or notes:** The repository ACL allows the sandbox process read access to the user Maven cache but denies opening its artifact lock. No Java/Maven process was visible through `Get-Process`; Windows `tasklist` and WMI process inspection returned access denied, so an exhaustive system process check was unavailable. Used the existing workspace cache at `target/maven-repository` with `target/maven-settings-e2e.xml` in offline mode. The first focused run invoked the formatter and rewrote unrelated clean source/test files; those changes were restored from HEAD. Subsequent runs used `-Dformatter.skip=true` and did not skip compilation or tests.
