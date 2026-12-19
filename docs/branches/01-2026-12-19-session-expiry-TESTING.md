# Active-User Session Keep-Alive Testing Guide

## Feature overview and testing objective
Verify that active authenticated users retain their existing server session, idle/hidden users do not generate keep-alive traffic, and expiration is clearly reported without discarding in-page form content.

## Preconditions and test environment
- **Application/build:** Current `session-expires` branch; run focused Maven tests and the existing Playwright E2E profile where available.
- **Environment/profile:** MockMvc for security/controller tests; isolated `e2e` profile for browser tests.
- **Services/configuration:** PostgreSQL and Playwright browser required for E2E; timing values should be overridden to short test intervals.
- **Preconditions:** Approved tenant user and OWNER authentication fixture as supported by existing E2E setup.

## Required test data
Synthetic approved tenant and enabled user; owner credentials/configuration for privileged-layout coverage.

## User roles and permissions
| Role/account | Required permissions | Test purpose |
|---|---|---|
| USER | Authenticated tenant access | Tenant heartbeat and shared navbar |
| ADMIN | Authenticated tenant admin access | Existing authorization behavior |
| OWNER | Authenticated owner access | Privileged layout heartbeat |
| Anonymous | None | 401 heartbeat; protected route still redirects to login |

## Test scenarios

### Positive test cases
#### HB-01 — Authenticated session response
Call GET `/session/heartbeat` with an authenticated existing session, without CSRF.
**Expected result:** 204, no-store/no-cache headers, no redirect, session remains the same.

#### HB-02 — Active activity window
Interact with a visible authenticated page and allow a short configured interval to elapse.
**Expected result:** Heartbeat is sent with same-origin credentials; shared script is included for tenant and owner pages.

#### HB-03 — Resume after idle
Allow inactivity beyond the configured active window, then interact or return focus to the visible tab.
**Expected result:** No requests while idle/hidden; a prompt heartbeat occurs if the prior request is sufficiently old.

### Negative validation scenarios
#### HB-04 — Anonymous request
Call heartbeat without authentication and inspect the session in MockMvc.
**Expected result:** 401 (not a login redirect or login-page 200), no session created, and no CSRF token needed for GET.

#### HB-05 — Session expiration response
Stub/produce heartbeat 401 while a form has entered values.
**Expected result:** A single non-intrusive expiration notice appears; no redirect/reload, further heartbeat stops, and entered DOM values/sessionStorage drafts remain.
The stale navbar greeting and Logout control are hidden; branding and application navigation remain visible. The notice and Sign in action remain visible.

#### HB-08 — Transient network failure
Cause the heartbeat request to fail at the network layer while the page is active.
**Expected result:** A bounded number of exponential-backoff retries occur; no session-expiration notice appears.

#### HB-09 — Request timeout
Hold the heartbeat fetch unresolved until its AbortController timeout expires.
**Expected result:** The request is aborted, in-flight state is released, retries stay within the configured limit, and no expiry notice appears.

#### HB-10 — Late response after logout initiation
Keep a heartbeat response pending, initiate the navbar logout form submission, then deliver a synthetic 401 response.
**Expected result:** The pending request is aborted/ignored; no expiry alert is added after logout starts.

### Authorization and tenant-isolation tests
#### HB-06 — Existing auth and access behavior
Verify tenant and OWNER authenticated sessions can heartbeat; an anonymous protected dashboard still redirects to login; ADMIN/USER/OWNER route authorization and existing CSRF restrictions remain.
**Expected result:** Heartbeat accepts all authenticated roles without widening unrelated route access.

#### HB-07 — Logout
Logout with CSRF, then verify the session is invalid and heartbeat does not continue.
**Expected result:** Existing logout redirects as before and subsequent protected navigation requires login.

#### HB-11 — Two tabs share one authenticated session
Log in in one tab, open the dashboard in a second tab in the same browser context, keep the second tab idle/backgrounded, then log out in the first tab and return focus to the second tab.
**Expected result:** The active tab sends heartbeats; the idle tab sends none independently. Its next heartbeat receives 401 after shared-session invalidation, with one request and one notice only.

### Regression tests
- [x] Existing `SecurityConfigCsrfTest` behavior remains unchanged for registration, support, API CSRF exceptions, and logout.
- [x] Existing `AuthenticationE2EIT` login, bad-credential, protected-route, and logout cases.
- [ ] Existing applicable Order/Vendor PO draft behavior is observed only for regression; known draft-restoration gaps are separate follow-up findings.

### Session configuration verification
- [x] Dev, QA, production retain `server.servlet.session.timeout=30m`.
- [x] No environment fixes `server.servlet.session.cookie.max-age`; HTTP-only and per-environment secure values remain unchanged.

### Database and migration verification
- [x] Not applicable; no schema or migration changes.

### PDF, export, and email checks
- [x] Not applicable; no PDF, export, or email behavior changes.

## Defect recording guidance
Record scenario ID, environment/build, role and tenant, exact steps, expected and actual result, evidence with sensitive data removed, severity, and reproducibility.

## Test execution checklist
- [x] Preconditions prepared.
- [x] Positive, negative, authorization, and regression scenarios executed where supported.
- [x] Session settings checked for all three profiles.
- [x] Actual results recorded below; unrun checks remain Not run/Blocked.

## Test results
| Scenario / area | Status (Pass / Fail / Blocked) | Tester / date | Evidence or defect reference |
|---|---|---|---|
| `SecurityConfigCsrfTest` | Pass | Codex / 2026-12-19 | Focused Maven command; 12/12, including USER/ADMIN/OWNER heartbeat, invalidated session, CSRF/logout/API, and protected-route redirect assertions |
| `SessionCookieProfileConfigurationTest` | Pass | Codex / 2026-12-19 | Same focused Maven command; 1/1 across dev, QA, production |
| `AuthenticationE2EIT` Playwright | Pass | Codex / 2026-12-19 | Direct Failsafe goals; 13/13 including network failure, timeout/backoff, late 401 after logout, multi-tab session sharing/invalidation, form DOM retention, logout, tenant and OWNER layouts |
| Prior broad Surefire phase reached by `verify` (not rerun in this review) | Fail | Codex / 2026-12-19 | 454 tests; `OrderControllerTest.ordersTemplate_displaysCreatedOnAndNullFallback` and `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields` failed. Failsafe did not run in that attempt; direct auth E2E then passed. |
| `git diff --check` | Pass | Codex / 2026-12-19 | Completed after final code/docs review; no whitespace errors |

**Overall status:** Focused feature checks pass; a prior broader suite attempt had two Order test failures.

**Blockers or notes:** The machine Maven settings initially targeted a non-writable `C:\.m2` path. Temporary settings pointed Maven at its existing cache and were removed after each run. Separate follow-up findings: Vendor PO `restoreDraft()` rebuilds rows but ignores saved header `values`, and create-mode initialization clears the draft; Order drafts are keyed by full path plus query, so URL variation can make an existing draft inaccessible. Neither draft flow changed here.
