
# ARCHITECTURE & BACKEND RULES (ULTRA-DETAILED – FINAL VERSION)

## PURPOSE
This document is the **authoritative engineering contract** for backend development in the Order Manager system.

It ensures:
- Deterministic behavior
- Strict separation of concerns
- Production-grade scalability
- Fault tolerance
- Observability
- Security

Violation of any rule → **DO NOT MERGE**

---

# 1. SYSTEM DESIGN PRINCIPLES

## Vendor PO number allocation
- Allocate original Vendor PO numbers through PostgreSQL `INSERT ... ON CONFLICT ... DO UPDATE ... RETURNING` counters scoped by Company and current prefix; never derive the next number from row counts or uncoordinated `MAX + 1` reads.
- Seed counters from the greatest existing numeric suffix per Company/prefix. Preserve counters after PO deletion. Prefixes derive from current Company names, so retain counters by prefix to prevent reuse after a name change.
- Perform allocation inside the PO creation transaction. Revisions retain their source PO number and do not allocate a counter value.
- The counter update rolls back with a failed PO creation transaction. An uncommitted suffix can be allocated again after rollback; committed suffixes remain retained after deletion.

## 1.1 Clean Architecture Alignment
System follows:
- Presentation Layer (Controller)
- Application Layer (Service)
- Domain Layer (Business rules)
- Infrastructure Layer (Repository, DB)

Rule:
👉 Dependencies must always point inward (Controller → Service → Domain → Infra)

---

## 1.2 Single Responsibility Principle (SRP)
Each class must have ONE reason to change.

Bad:
- Service handling validation + DB + formatting

Good:
- ValidationService
- VendorPoService
- PricingService

---

## 1.3 Separation of Concerns
STRICT separation:
- UI logic → Controller/View
- Business logic → Service
- Persistence → Repository

---

# 2. REQUEST LIFECYCLE (DETAILED)

## Step-by-step Flow:

1. HTTP Request received
2. Controller maps to DTO
3. DTO validated (annotation-level)
4. Service invoked
5. Business validation executed
6. Repository interaction
7. Entity persisted
8. Response DTO created
9. Response returned

---

# 3. CONTROLLER DESIGN (ADVANCED)

## Rules:
- Must be thin
- Must not contain loops/conditions for business rules
- Must not transform entities

## Template:
```
@PostMapping
public ResponseEntity<ApiResponse> create(@Valid @RequestBody CreateDto dto) {
    return ResponseEntity.ok(service.create(dto));
}
```

---

# 4. SERVICE DESIGN (CORE LOGIC)

## Rules:
- All business rules here
- Must be stateless
- Must be idempotent where required

## Idempotency Example:
- Creating same order twice should not duplicate data

---

## Transaction Boundary
```
@Transactional
public void createOrder(...)
```

Rules:
- Only at service layer
- Avoid nested transactions unless required
- For bulk work requiring row-level failure isolation, keep each row write within its repository/service transaction; record the row outcome and continue after a failed row. Do not wrap the whole batch in one transaction unless all-or-nothing behavior is intended.
- Catch recoverable row failures only after the row transaction has rolled back (for example, repository integrity violations). Unexpected persistence/runtime failures must abort the batch response rather than produce partial counts that imply the batch completed reliably.
- For externally retried bulk writes, claim a tenant-scoped idempotency key under a database unique constraint and commit that claim before processing. Bind the key to a content fingerprint, persist the final response, and never automatically reclaim unresolved `IN_PROGRESS` work unless each committed row has a durable atomic checkpoint.

### Spreadsheet Upload Validation
- Enforce configured multipart byte limits before controller processing and validate the workbook's actual OOXML content; never trust the filename extension or MIME header alone.
- Validate required worksheet headers and cap populated data rows before mapping records. Do not evaluate formulas from user-uploaded workbooks; reject unsupported cell types instead of coercing them into valid-looking values.
- Return controlled file-level errors separately from row-level business validation errors, without exposing parser internals.
- Bulk import normalizes one DTO representation before field validation and duplicate lookups; preview and registration must both reparse and run the same normalization/validation path. Keep those normalizations scoped to bulk import unless single-record behavior is deliberately changed.

---

# 5. DTO MAPPING STRATEGY

## Options:
- Manual mapping (recommended for control)
- MapStruct (for large systems)

## Rules:
- Never expose Entity
- Always convert both ways

---

# 6. ERROR HANDLING (PRODUCTION GRADE)

## Global Exception Handler

```
@ControllerAdvice
public class GlobalExceptionHandler {}
```

## Categories:
- ValidationException
- BusinessException
- SystemException

For JSON error responses, expose timestamps as ISO-8601 strings (for example
`Instant.now().toString()`) rather than Java-time objects in response maps. This keeps error
serialization independent of Jackson Java-time module registration. Generic error responses must
retain a controlled public message and must not expose exception details or request paths; cover
this by serializing the response body with a plain Jackson `ObjectMapper` in a regression test.

---

# 7. LOGGING STANDARD

## Requirements:
- Every request must have correlationId
- Log format must be structured

Example:
```
[correlationId] [service] [method] [status]
```

---

## Logging Levels:
- INFO → business events
- WARN → unexpected but recoverable
- ERROR → system failure

---

# 8. PERFORMANCE ENGINEERING

## MUST:
- Use pagination
- Use indexes on DB
- Avoid N+1 queries
- Before adding a secondary dashboard query, check whether its records are a subset of an already loaded tenant-scoped dashboard result. When query boundaries match, derive the secondary view in memory and preserve its remaining status, cutoff, and sort rules.
- For dashboard pages that need only a subset of order data, use a dashboard-specific scalar DTO projection rather than fetching a full `Order` graph. If cards need item summaries, fetch only item names and quantities for all selected order IDs in one tenant-bounded request path, ordered by item ID for deterministic output; avoid collection-fetch pagination and per-order queries.

## Lazy vs Eager:
- Default → Lazy
- Use eager only when needed
- When a Spring Data JPA `@EntityGraph` is used, explicitly include every association read by the view or service after the repository call. Fetch graphs can leave omitted relationships unavailable after the persistence context closes, even when the entity mapping declares them eager.

---

## Caching Strategy
- Use caching for read-heavy data
- Invalidate cache on updates

---

# 9. DATABASE STRATEGY

## Flyway Rules:
- Versioned scripts
- No manual DB edits

---

## Naming:
- snake_case in DB
- camelCase in Java

---

# 10. SECURITY HARDENING

## Authenticated session heartbeat
- Keep browser session extension separate from application availability keep-alive. The authenticated `GET /session/heartbeat` endpoint is read-only, performs no business/database work, and returns 204 only for an authenticated request backed by an existing servlet session.
- Return 401 with no-store headers for anonymous/expired heartbeat requests using an endpoint-specific authentication entry point. Exclude only this endpoint from saved-request session creation so an anonymous heartbeat cannot create a session. Preserve normal form-login redirects, MVC CSRF protection, and all existing authorization rules.
- The shared authenticated layout may send heartbeats only for a visible, recently active page. Never use a heartbeat to create a session, reauthenticate, clear drafts, or redirect/reload on expiration. Keep the server inactivity timeout authoritative and use a browser-session cookie rather than a fixed cookie max-age.

## Rules:
- Validate all inputs
- Never trust client-side validation
- Enforce role-based access in backend
- For tenant-owned records loaded by an ID route, including GET edit forms, derive the Company ID
  from the authenticated context and use a company-scoped repository/service lookup. Never render
  a record resolved only by its global ID; return the route's safe not-found/collection behavior.

---

## CSRF:
- Enabled for MVC
- Disabled for /api/**

---

# 11. CONCURRENCY & DATA INTEGRITY

## Scenarios:
- Multiple users editing same PO
- Duplicate submissions

## Solutions:
- Optimistic locking
- Version fields

---

# 12. FAILURE SCENARIOS

## Must handle:
- DB failure mid-transaction
- Partial updates
- Network failure
- Document/PDF rendering must treat an absent optional collection as empty when an empty section is valid, rather than failing during iteration.

---

# 13. API VERSIONING

## Strategy:
- /api/v1/
- Backward compatibility maintained

---

# 14. ANTI-PATTERNS (STRICT)

❌ Fat controllers  
❌ Business logic duplication  
❌ Direct DB exposure  
❌ Missing validation  
❌ Ignoring transaction boundaries  

---

# 15. ENFORCEMENT CHECKLIST

Before merge:

- [ ] Controller thin
- [ ] DTO used
- [ ] Service owns logic
- [ ] Validation complete
- [ ] Logging added
- [ ] Performance considered
- [ ] Tests written

---

# FINAL RULE

This document is enforceable.

If any guideline is violated:
👉 REJECT PR
# Vendor PO lifecycle safety

- Vendor PO updates must load the record with `findByIdAndCompany_Id` using the authenticated company context and may mutate it only while its status is `DRAFT`.
- Every non-DRAFT status is temporarily immutable until the dedicated revision workflow exists. MVC handlers must not reset status after update; the service guard is authoritative.
- Vendor PO calculation must validate input and calculated values against persisted numeric precision before repository writes. If a database integrity exception still occurs, handlers must show generic actionable form feedback and must not expose SQL details. The global exception fallback must never return raw exception messages or request paths to users; keep diagnostic details in server logs only.

# Company Address rules

## Order line price and GST binding
- Order create/edit forms submit line base prices as `itemPreGstUnitPrices`; MVC handlers must bind that exact parameter and persist the base price with the item's product GST rate.
- When reopening legacy order rows without a stored pre-GST price, derive the base price from the row's actual product GST percentage. If no usable GST rate exists, preserve the legacy inclusive unit price without applying tax again.
- Resolve submitted Product IDs through `findByIdAndCompany_Id` using the authenticated Company ID. Reject missing or foreign Products before saving; never use an unscoped Product lookup in tenant order binding.
- OrderItem does not snapshot historical GST percentage. Legacy reconstruction uses the current Product GST rate, so a catalog rate change can change the reconstructed base price and recalculated total.

## Dashboard shared company name
- `GlobalModelAttributes` provides `companyName` to MVC views from the authenticated User's Company. DashboardController and other controllers must not repeat a Company lookup solely to set this shared display attribute; keep Company reads needed for other operations.

## Order creation timestamps and paginated lists
- Persist `Order.createdAt` as an immutable UTC `OffsetDateTime` set in `@PrePersist`, so MVC, REST, and service persistence paths share one timestamp rule.
- Before backfilling from a timezone-less timestamp, verify the historical writer/server timezone from operational evidence. If it cannot be verified, block the migration; do not assume UTC from the SQL type or current server configuration.
- Keep `orderDate` as the business-date filter field. Dashboard queries remain company-scoped DTO projections with batched items; Orders history uses company-scoped database pagination and has no default date predicate.
- Order list ordering is `createdAt DESC NULLS LAST, id DESC`. For paginated entity lists, fetch only to-one relationships in the page query and batch lazy collections to avoid collection-fetch pagination in memory. Keep `OrderController` aligned with `OrderService.searchOrderList(...)` and its `Page<OrderListRow>` contract; the service batches item summaries for the selected page inside a read-only transaction, and the template consumes those rows instead of traversing lazy item collections.
- Render an Orders-list creation timestamp from the same tenant-scoped paginated row already returned to the view; do not issue per-row timestamp lookups or add collection fetches to the page query.
- Keep persisted creation timestamps and repository sort instants in UTC. Convert only for display with the centrally configured `app.display.time-zone` (default `Asia/Kolkata`), using `atZoneSameInstant`; never use the JVM or browser default timezone for Created On output.
- Treat absent date boundaries as no date filter; reject one-sided and inverted ranges with a clear validation message.
- Parse optional Orders date parameters inside the controller's filter-validation path. Malformed dates should follow the safe all-history fallback and clear date/search model values so displayed controls match the returned query.

- Company Address records are tenant-owned through a required `company_id`; tenant-facing reads and mutations must derive Company ID from `SecurityContextHelper` and use Company-scoped repository queries.
- Serialize address create/default/deactivate operations by locking the owning Company row. Database partial unique indexes enforce at most one active Bill To and Ship To default per Company; application workflows must preserve exactly one of each.
- Keep legacy Company address/GSTIN/state columns intact and do not synchronize later Company profile edits into existing Company Address records.
- Validate address forms both at MVC binding and service boundaries. Require moving default roles before deactivation; never hard-delete address history.
- Activation preserves address fields and never assigns a default. Default deactivation requires explicit active replacements for every role held by that address; Company Details reads only the active default Bill To address and uses its GSTIN with legacy Company GSTIN fallback.
- Drug License Number is optional address metadata; persist and display it for future workflows without consuming it in Vendor PO output until the snapshot phase.
- Bean Validation annotations require a validation provider on the runtime classpath; use `spring-boot-starter-validation` when MVC and service validation are part of a feature.

## Vendor PO snapshot and revision rules
- New and revised POs must resolve Company, Vendor, Product, address, and delivery-term identifiers through Company-scoped repository methods using the authenticated tenant. Resolve default Terms & Conditions from the authenticated Company configuration and persist the resolved text on the PO revision.
- Snapshot the Company's legacy free-text `Company.address` into a dedicated Vendor PO header address field. Do not derive this header snapshot from Bill To or Ship To. Render the header from that persisted field on both the first page and Terms & Conditions page; render Bill To and Ship To only from their respective snapshots.
- For historical PO address backfills, populate only DRAFT rows from a nonblank current Company address. Do not rewrite Bill To/Ship To snapshots, issued PDF bytes, or issued-row header data; render an unavailable legacy header snapshot as absent rather than inventing address details.
- Store issue-time buyer/vendor/address/terms/financial values on the PO revision. Issued PDF generation reads those snapshots and persisted totals; it does not load live Company or Vendor data or calculate tax.
- DRAFT is the only editable PO status. Amendments create a new revision row and retain the old issued PDF. A Company+PO number+revision unique constraint protects numbering.
- Money uses BigDecimal and explicit two-decimal HALF_UP rounding. GST place-of-supply uses Bill To and Vendor GST state codes; missing codes follow the documented inter-state fallback. Charge tax treatment must be explicit.

## Tenant-owned form submissions
- Validate submitted entity IDs on both GET and POST paths using a lookup scoped to the authenticated Company. Never trust the Company or entity relationship carried by a bound form object.
- On updates, copy only editable form fields onto the company-scoped persisted entity; preserve its ID, Company, and server-managed fields. Reject missing or foreign IDs before saving.
- Resolve every submitted tenant-owned reference, including Product Vendor selections, through the same authenticated Company scope. Reject foreign or nonexistent references before any persistence.

- For paginated order list pages that need item summaries, keep the tenant-scoped page query free of collection fetches. Batch-project item names and quantities for only the returned page IDs, compute display summaries within a service transaction, and pass them to the view through a display DTO. Views must not traverse lazy entity collections when OSIV is disabled.
- Verify paginated collection safety with test-scoped SQL capture and, where supported, Hibernate `hibernate.query.fail_on_pagination_over_collection_fetch=true`. Confirm the page SQL carries database pagination, the item-summary query is a single batch over only current-page IDs, and any count query retains the same tenant and active filters. Spring Data may infer totals and skip a count query for some page shapes; do not treat that as a missing query. Avoid production-wide statistics or SQL logging solely for tests.
