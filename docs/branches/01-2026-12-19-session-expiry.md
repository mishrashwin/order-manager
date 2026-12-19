# Active-User Session Keep-Alive

## Branch and objective
- **Git branch:** `session-expires`
- **Documentation record:** `01-2026-12-19-session-expiry`
- **Objective:** Keep an existing authenticated session alive only while its user is actively interacting with an application page.
- **Status / dates:** Implemented and verified 2026-12-19.

## Problem statement
Users may lose unsaved form input after the 30-minute server inactivity limit while working without making backend requests.

## Scope
- **Included:** A lightweight authenticated heartbeat, shared activity-aware browser polling, session-cookie scope correction, focused tests, and documentation.
- **Excluded:** Business modules, database/schema, authentication workflow, Render keep-alive scheduler, draft restoration redesign, commit/push.

## Features implemented
- [x] `GET /session/heartbeat` reports existing authenticated session validity without creating a session.
- [x] Shared navbar loads activity-aware heartbeat code; 5-minute interval and 10-minute active window.
- [x] Session expiration is reported in-page without redirecting or discarding form content.
- [x] Dev, QA, and production retain 30-minute server timeout and use browser-session cookies.

## Technical implementation summary
Added `SessionHeartbeatController`, `session-heartbeat.js`, and one authenticated-navbar script include. Timing uses `app.session-heartbeat.interval-ms` (300000) and `app.session-heartbeat.active-window-ms` (600000), injected as data attributes for test overrides. Requests use a 15-second abort timeout and at most three exponential-backoff retries for transient errors. HTTP 401 is terminal for the current page. The interval and pending retry are cleared on terminal expiration, logout, and permanent page hide; persisted pages retain back/forward-cache behavior. `KeepAliveScheduler` is unchanged.

## Database and entity changes
None.

## API, controller, and service changes
Spring Security's authenticated `anyRequest` rule enforces authentication for the heartbeat across all existing roles. The route is tenant-neutral: it identifies no tenant and reads no company, user, or business data. After authentication, the controller checks `request.getSession(false)` and returns 204 only when an existing servlet session is present; it does not create a session or change credentials/security context. An endpoint-specific request-matcher entry point returns 401 with no-store headers for unauthenticated/expired requests and preserves `/login` as the default elsewhere. The request cache excludes only heartbeat, so an anonymous probe cannot create a saved-request session. MVC CSRF and authorization rules remain as before.

## UI, template, and static asset changes
Added one deferred `session-heartbeat.js` include in `unified-navbar.html`, guarded by `isAuthenticated()`. It detects pointer, keyboard, scroll, touch, input/change, focus, and visibility activity; prevents overlap; aborts a request after its timeout; and limits transient-error retries to three with exponential delay. Network errors/timeouts never display expiration UI. On confirmed HTTP 401, it hides only the stale greeting and logout navbar items while retaining branding/navigation. The accessible one-time alert explains that current values remain visible and navigation may lose unsaved data, and offers a user-controlled sign-in link. It does not redirect, reload, or clear drafts. Login, PDF, and AJAX fragments do not include the shared navbar.

## Business rules and validations
Heartbeat refreshes normal servlet session inactivity only when user activity is recent and the tab is visible.

## Security and tenant isolation
Spring Security requires authentication before the controller runs; USER, ADMIN, and OWNER access is covered. The heartbeat is tenant-neutral, performs no database/business-data access, and only validates the existing servlet session via `getSession(false)`. Anonymous heartbeats use a dedicated 401 entry point, and the heartbeat path is excluded from saved-request caching to prevent session creation. Existing form-login redirects, role authorization, MVC CSRF behavior, and the AccessDeniedHandler remain unchanged.

## Configuration changes
Removed fixed `server.servlet.session.cookie.max-age=1800` in dev, QA, and production. Each retains a 30-minute server timeout and prior HTTP-only/secure values. Independent `app.session-heartbeat.*` properties configure the existing interval/window plus a 15-second request timeout, 1-second retry base, and three-retry limit; these do not use `app.keepalive.enabled`.

## Migration details
None.

## Dependencies and prerequisites
Existing Spring MVC/Security, Thymeleaf, and Playwright infrastructure only; no new dependency planned.

## Known limitations
- Browser activity is an approximation of active use; hidden tabs do not send heartbeats.
- Draft restoration gaps in Vendor PO and Order flows are separate follow-up findings and are not addressed here.

## Future enhancements
- Separately assess Vendor PO and Order draft-restoration weaknesses.

## Related commits and PRs
Not available; no commit or push is planned.

## Documentation updates
- [x] Root README updated with active-user session behavior.
- [x] Architecture/security guidance and test records updated.
- [x] Paired testing guide created: [01-2026-12-19-session-expiry-TESTING.md](01-2026-12-19-session-expiry-TESTING.md)

## Decisions and outcomes
- **Decision:** Heartbeat requests are GET and require the existing authenticated session; an endpoint-specific entry point returns 401.
- **Outcome:** Focused MockMvc/profile tests passed (13 tests). Playwright authentication E2E passed (13 tests), including resilience and shared-session multi-tab scenarios. A prior full Surefire run exposed two Order test failures outside this feature; see testing guide.
