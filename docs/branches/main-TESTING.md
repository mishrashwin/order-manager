# Branch Testing Guide: `main`

## Feature overview and testing objective
Verify the Orders controller compiles against the current `OrderService.searchOrderList(...)` contract and retains normal and invalid-filter list behavior.

## Preconditions and test environment
- **Application/build:** Repository Maven project.
- **Environment/profile:** Unit tests; no external services required.
- **Services/configuration:** Mockito-backed controller and service tests.
- **Preconditions:** Java 17 and Maven dependencies available.

## Required test data
A tenant ID and representative Orders/list rows; no database fixtures are required for unit tests.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| Authenticated tenant user | Orders list access | Verify tenant-scoped service invocation |

## Test scenarios

### Positive test cases
#### ORD-FIX-01 — Default all-history list
Run `mvn -Dtest=OrderControllerTest,OrderServiceTest test`.

**Expected result:** Controller invokes `searchOrderList` with tenant ID and paging; model contains `OrderListRow` values consumed by the template.

### Negative validation scenarios
#### ORD-FIX-02 — Invalid date filters
The same test command covers partial and malformed date fallback.

**Expected result:** Controller preserves the validation message, clears stale date/search model state, resets page, and loads all history through `searchOrderList`.

### Authorization and tenant-isolation tests
The controller obtains company ID from `SecurityContextHelper`; service repository methods remain company scoped. No cross-tenant access was changed.

### Regression tests
- [ ] Verify product summaries remain supplied as `OrderListRow` values.
- [ ] Verify existing search and date-range list scenarios.

### Database and migration verification
Not applicable; no persistence/query changes.

### PDF, export, and email checks
Not applicable.

## Defect recording guidance
Record scenario ID, environment/build, role and tenant, exact steps, expected and actual result, sanitized evidence, severity, and reproducibility.

## Test execution checklist
- [ ] Focused controller and service tests executed.
- [ ] Positive list flow verified.
- [ ] Invalid-filter fallback verified.
- [ ] Tenant-scoped service invocation verified.

## Test results

| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| ORD-FIX-01/02 | Not run | Codex / 2026-12-16 | User reported compile error; tests not requested or executed |
| CoreModulesReadOnlyE2EIT.userTenant_readsOnlyOwnCoreModuleData | Pass | Codex / 2026-12-16 | Exact requested Maven command; 1 test, 0 failures/errors/skips |

**Overall status:** Pass for the requested E2E scenario; ORD-FIX unit tests not run.

**Blockers or notes:** The initial assertion incorrectly expected all four item-summary fixtures on page one. Current rendered ordering puts ITEM 3/4 on page one and ITEM 1/2 on page two; the fixture contains 12 Orders, so page two has two rows. The foreign-order redirect restores the USER's saved search query; the test now checks the pathname and still checks that the other tenant's order marker is absent.
