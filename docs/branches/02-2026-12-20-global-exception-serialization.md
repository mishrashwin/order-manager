# Branch: GlobalExceptionHandler JSON serialization reliability

## Branch and objective
- **Branch name:** `main`
- **Feature / development objective:** Ensure global JSON error responses serialize reliably and preserve safe generic error content.
- **Status / dates:** Implemented 2026-12-20.

## Problem statement
`GlobalExceptionHandler` placed `LocalDateTime` in JSON response maps. The previous unit test inspected the map without invoking Jackson, so it did not reproduce the reported serialization failure.

## Scope
- **Included:** Use serialization-safe timestamp strings, exercise actual Jackson serialization, verify HTTP 500 and safe response fields.
- **Excluded:** Broader exception-handler redesign and reconstruction of the historical triggering request.

## Features implemented
- [x] Timestamp fields in the handler's JSON error responses use ISO-8601 UTC strings.
- [x] Generic handler regression test serializes the body using plain Jackson and checks status, fields, and redaction.

## Technical implementation summary
Replaced `LocalDateTime.now()` with `Instant.now().toString()` for generic, order-not-found, and non-vendor upload-size error responses. Updated `GlobalExceptionHandlerTest` to call `ObjectMapper.writeValueAsString()` and parse the result, validating timestamp, status, error, message, and absence of exception details and path.

## Database and entity changes
None.

## API, controller, and service changes
No route or status changes. Generic errors remain HTTP 500 with the existing controlled message; the timestamp is now a JSON string.

## UI, template, and static asset changes
None.

## Business rules and validations
Unexpected exception content and request paths must not be reflected in generic error JSON.

## Security and tenant isolation
No authentication, authorization, or tenant behavior changed. Generic error details remain hidden from clients.

## Configuration changes
None; timestamp serialization does not require custom Jackson configuration.

## Migration details
None.

## Dependencies and prerequisites
Existing Jackson dependency; no new dependency.

## Known limitations
- Historical Core Modules report does not identify the original request URI or exception, so the trigger cannot be determined from available records.
- Runtime test outcome is recorded in the paired testing guide.

## Future enhancements
Review the historical trigger if sanitized production logs or a reproducible E2E case become available.

## Related commits and PRs
None; no commit or push performed.

## Documentation updates
- [x] README unchanged: this internal reliability fix adds no setup or user capability.
- [x] Backend architecture guidance and testing records updated.
- [x] Paired testing guide: [02-2026-12-20-global-exception-serialization-TESTING.md](02-2026-12-20-global-exception-serialization-TESTING.md)

## Decisions and outcomes
- **Decision:** Place an ISO-8601 string in response maps to avoid dependence on Java-time module registration.
- **Outcome:** Focused test passed 2/2 and related controller tests passed 41/41. Full suite ran 456 tests with one failure and one error in the two previously recorded, unrelated Order tests; see the paired testing guide.
