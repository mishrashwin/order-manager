# Order Manager — Database Optimization Playbook

**Branch:** `db_optimize`
**Primary objective:** Reduce Neon PostgreSQL network transfer to **2–3 GB/month**, staying comfortably below the 5 GB/month Free-plan limit.
**Scope:** Query/fetch optimization, measured caching, and request reduction. Migration to another database provider is out of scope unless explicitly reconsidered.

## 1. Non-negotiable safeguards

- Work only on `db_optimize`; do not commit directly to `main`.
- Use local analysis database `order_manager_analysis_v2` for development and testing.
- Never run experiments or destructive scripts against production.
- Preserve the production backup and local restored database.
- Never expose passwords, credentials, tokens, or unredacted personal data in logs or commits.
- Do not commit local-only `application-dev.properties` changes or the reference ZIP.
- Preserve multi-tenant isolation: every tenant-owned query must retain the correct company restriction.
- Preserve PO numbering/revisions, immutable financial snapshots, GST calculations, status transitions, permissions, and PDF generation.
- Do not delete or relocate stored binary data as part of query optimization.
- Avoid dependencies, schema migrations, caching, or broad mapping changes unless specifically justified.
- Every new or materially changed method must have a brief 1–2 line purpose comment.

## 2. Required development cycle

For **each** optimization:

1. **Inspect** — Trace controller, service, repository, entity mappings, templates, and frontend calls.
2. **Baseline** — Capture SQL, query count, pagination behavior, response behavior, and relevant Neon transfer metrics where available.
3. **Diagnose** — Separate confirmed evidence from assumptions.
4. **Plan** — Propose the smallest isolated change and identify regression risks.
5. **Implement** — Change only the relevant path; avoid unrelated refactoring.
6. **Test** — Add/update focused tests. Verify tenant isolation, null/empty cases, sorting, filtering, pagination, and permissions as applicable.
7. **Compare** — Capture SQL after the change; compare selected columns, query count, rows, pagination, and behavior.
8. **Review** — Inspect the diff for accidental changes, secrets, debug logging, and unrelated files.
9. **Record** — Update the optimization log with evidence and results.
10. **Commit** — Commit only reviewed implementation, tests, and required docs. Keep local config and ZIP files untracked.

Do not proceed to the next optimization until the current one passes its acceptance criteria.

## 3. Optimization priorities

1. **Vendor PO list**
   - Replace entity-heavy paginated loading with a lightweight DTO/projection.
   - Fetch item/product summaries in one batch query for only the page's PO IDs.
   - Avoid fetching PO/company logos, signatures, PDFs, and unused relationships.
   - Ensure SQL pagination is applied in the database; eliminate collection-fetch pagination warnings.
2. **Company binary assets**
   - Avoid loading company logo/signature data on ordinary page requests.
   - Load assets only on paths that render or download them.
3. **Dashboard**
   - Inspect repeated aggregates, counts, and duplicate queries.
   - Prefer focused aggregate/projection queries over loading full entities.
4. **JPA fetch behavior**
   - Identify N+1 queries and unnecessary eager relationships from actual SQL.
   - Do not blindly change `EAGER` mappings or assume `@Basic(fetch = LAZY)` works without verifying Hibernate behavior/enhancement.
5. **Caching**
   - Consider bounded Caffeine caches only after query/fetch paths are corrected.
   - Cache immutable DTOs or byte data, not managed JPA entities.
   - Include `companyId` in tenant-specific cache keys.
   - Define TTL, size/weight bounds, and explicit invalidation on writes.
   - Cache on demand; do not retain all PO snapshots indefinitely.
6. **Frontend/request patterns**
   - Inspect repeated AJAX calls, polling, duplicate page requests, and oversized responses.
7. **Final measurement**
   - Compare transfer, query volume, SQL shape, and application behavior over a representative period.

## 4. Current confirmed baseline

- Production DB: Neon PostgreSQL; application hosting: Render.
- Development application: local PostgreSQL 18.4 database `order_manager_analysis_v2`.
- Restored analysis database contains the public schema; it is not a byte-for-byte Neon clone.
- Current branch: `db_optimize`.
- Latest known baseline commit: `8d66cc9` (`Main to deploy (#81)`).
- Local working-tree items to preserve and keep out of commits:
  - Modified `src/main/resources/application-dev.properties` (local analysis DB configuration).
  - Untracked `order-manager_2026-11-26.zip` (source reference snapshot).

### Vendor PO list SQL findings

A real `/list-ajax` request showed:

- PO SQL selected `buyer_logo_data`, `buyer_signature_data`, and `issued_pdf`.
- The joined `companies` row selected `logo_data` and `signature_data`.
- The query joined PO items and other entities through an entity graph.
- Hibernate logged `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory`.
- The list fragment did not need those binary fields.
- The user lookup was observed twice during the request path; investigate separately after the higher-impact list issue.

These findings confirm unnecessary binary-column selection and in-memory pagination for the observed request. They do **not** prove the exact monthly bytes transferred or establish this as the sole cause of previous quota usage.

## 5. Current implementation task: Vendor PO list

Implement a focused read-model change:

- Add a lightweight list DTO containing only fields rendered by the existing list.
- Add paginated repository DTO queries with company filtering and current-revision filtering.
- Preserve search behavior: PO number, PO vendor-name snapshot, vendor company name, and product name.
- Use an explicit count query where required.
- Do not fetch the `items` collection in the paginated query.
- Fetch product names and quantities for the page's PO IDs in one batch query.
- Build the same display summary as the current UI, including existing quantity formatting and `-` for no usable products.
- Update only the `/list-ajax` service/controller/template path.
- Keep existing entity-based methods for edit, revision, PDF, issue, resend, and delete workflows.

### Acceptance criteria

- No collection-fetch pagination warning for the PO list.
- PO list SQL does not select `buyer_logo_data`, `buyer_signature_data`, `issued_pdf`, `companies.logo_data`, or `companies.signature_data`.
- Database applies pagination to the PO page query.
- Summary query fetches items only for IDs on the requested page.
- No N+1 query pattern is introduced.
- Search, sort, page metadata, UI output, and company isolation remain unchanged.
- Existing PO edit, revision, PDF, issue, resend, and delete workflows remain unaffected.
- Focused tests and relevant regression tests pass.

## 6. Measurement and reporting

For each task, record:

| Measure | Before | After |
|---|---:|---:|
| SQL statements per representative request | | |
| Rows/entities loaded | | |
| Unnecessary binary columns selected | | |
| Pagination applied in SQL | | |
| Response correctness / regression tests | | |
| Neon network transfer (representative period) | | |

Neon transfer is the primary outcome metric, but it is not a per-query metric. Compare like-for-like representative periods. Do not claim transfer reduction from SQL shape alone; report it as an expected benefit until measured.

## 7. Logging and security

- Enable SQL logging only temporarily in the local development profile.
- Avoid `org.hibernate.orm.jdbc.bind=TRACE` unless bind values are essential for a specific diagnosis.
- Never share logs containing passwords, tokens, personal contact details, or sensitive business data.
- Remove temporary verbose SQL/bind logging after diagnosis.
- Do not log binary payloads or full entity `toString()` output.

## 8. IDE agent instructions

Before editing, read this file and the project's existing architecture/backend rules, multi-tenant/domain rules, UI design system, and testing standards.

For every task, the IDE agent must:
- inspect actual code rather than assume names or behavior;
- explain the confirmed issue and intended minimal change;
- preserve existing contracts and tenant boundaries;
- add a brief purpose comment to every new or materially changed method;
- write/update tests;
- run focused tests, then relevant broader tests;
- inspect and report the final diff;
- list changed files, commands/tests executed, results, and known limitations;
- stop and report blockers instead of silently weakening tests or changing unrelated code.

## 9. Optimization log

Append one entry per completed optimization:

### 2026-12-02 — Phase 2 company asset test validation
- **Problem confirmed:** Two Admin controller tests stubbed the ordinary Company lookup although the display/edit asset views now explicitly call `getCompanyWithAssets`. The PDF integration fixture used a total of ₹1,180,000,000 while asserting words for ₹1,000,000,000.
- **Evidence/baseline:** Before this validation, the focused suite reported 92 passed, 1 failed, and 2 errors. These three test failures did not indicate a production defect.
- **Change made:** Updated the controller mocks and authenticated-company-ID assertions, corrected the PDF words expectation, added signature-only asset update and missing-company asset lookup tests, and strengthened revision-copy checks for independent binary/address snapshots and financial total preservation. Production code was not changed.
- **Files changed:** `AdminControllerTest.java`, `CompanyServiceTest.java`, `VendorPdfServiceIntegrationTest.java`, `VendorPoServiceTest.java`.
- **Tests run and results:** `mvn "-Dtest=AdminControllerTest,CompanyServiceTest,VendorPoServiceTest,VendorPdfServiceSnapshotTest,VendorPdfServiceIntegrationTest" test` — Pass, 79 tests, 0 failures/errors. The first attempt stopped at test compilation due to a missing test import; fixed before the passing run.
- **Before/after SQL or query-count comparison:** Not measured in this test-only task. Phase 2 implementation evidence remains the prior runtime observation that ordinary PO list SQL no longer selects company logo/signature columns.
- **Neon transfer comparison (period):** Not measured; no production database was accessed.
- **Risks or follow-up:** Company asset retrieval uses the Company ID supplied by the controller's authenticated tenant context; there is no separate tenant-scoped Company-asset API. Continue verifying that ID handoff. Phase 2 tests now pass; proceed to Phase 3 only when its acceptance scope begins.
- **Commit:** Not committed (explicitly deferred).

### 2026-12-02 — Phase 3.1 dashboard urgent query elimination
- **Problem confirmed:** Dashboard loaded all urgent orders by delivery date, then filtered them to the same inclusive order-date range already returned by the main tenant-scoped dashboard query.
- **Evidence/baseline:** `DashboardController` called `getOrdersByCompanyIdAndDateRange(companyId, start, end)` and separately `getUrgentOrdersByCompanyId(companyId)`. The latter selected by `companyId` and `deliveryDate <= today + 7`, excluded final statuses, sorted ascending, and was then filtered by inclusive `orderDate` bounds in the controller. Thus its final records were a subset of the main result.
- **Change made:** Reused the date-range order list and retained urgent delivery cutoff, overdue inclusion, final-status exclusions, and delivery-date ordering. Removed the unused urgent-order repository method.
- **Files changed:** `DashboardController.java`, `OrderService.java`, `OrderRepository.java`, `DashboardControllerTest.java`, `OrderServiceTest.java`, related architecture/testing/branch documentation.
- **README impact:** None; this internal query optimization does not change application capabilities, setup, or usage.
- **Tests run and results:** `mvn "-Dtest=DashboardControllerTest,OrderServiceTest" test` — Pass, 26 tests, 0 failures/errors.
- **Before/after SQL or query-count comparison:** Source path had two Company-scoped order selects; after change the urgent select is gone and the same date-range select supplies both models. Runtime SQL capture was not available because the local dashboard redirected to login without an authenticated tenant session.
- **Neon transfer comparison (period):** Not measured; production was not accessed.
- **Risks or follow-up:** Keep boundary/status/cutoff tests with future changes. No DTO projection, caching, or company lookup change included.
- **Commit:** Not committed.

### 2026-12-02 — Phase 3.2 dashboard lightweight DTO projection
- **Problem confirmed:** Dashboard date-range reads hydrated full `Order` entities with eager company/client relationships and fetched item/product graphs, although dashboard cards/modal/notifications use only scalar order details, client name, and item product-name/quantity summaries.
- **Evidence/baseline:** `DashboardController` loaded `List<Order>` using the entity-graph date-range repository method. Template audit identified order ID, client name, legacy product/quantity fallback, total amount, PO number, status, order date, delivery date, order note, and item product name/quantity as required. Product entity fields are not rendered. Before-query SQL was not captured separately for Phase 3.2.
- **Change made:** Added tenant/date-scoped `DashboardOrderDTO` scalar JPQL and `DashboardOrderItemDTO` batch JPQL restricted to projected order IDs. Service attaches batch rows and applies the urgent cutoff/status/sort rules to the same projection list. Existing entity-based methods remain available to other workflows.
- **Files changed:** Dashboard DTOs, `OrderRepository`, `OrderService`, `DashboardController`, focused repository/service/controller tests, backend performance rule, testing matrix/progress, and paired branch docs.
- **README impact:** None; dashboard behavior and setup are unchanged. This internal read-path optimization is documented in this playbook.
- **Tests run and results:** `mvn "-Dtest=DashboardOrderProjectionRepositoryTest,DashboardControllerTest,OrderServiceTest" test` — Pass, 31 tests, 0 failures/errors.
- **Before/after SQL or query-count comparison:** After-change H2 SQL was runtime-captured by the repository test: order select contains the ten selected order/client values; item select contains parent order ID, product name, and quantity, ordered by item ID, with one `IN (...)` batch for the fixture. Service test verifies one batch call over all result IDs and zero item calls for empty results. Source comparison establishes old entity graph fetched company/client/item/product; no before SQL trace was captured. H2 SQL validates query shape, not PostgreSQL production execution.
- **Neon transfer comparison (period):** Not measured; no production database was accessed.
- **Risks or follow-up:** The previous item collection declared no ordering, so exact historical item-summary ordering is unspecified. The optimized summary now deterministically uses ascending `OrderItem.id`; tests cover IDs inserted out of order and legacy fallback when no item rows exist.
- **Commit:** Not committed (explicitly deferred).

### 2026-12-05 — Phase 3.3 remove redundant Dashboard Company lookup
- **Problem confirmed:** DashboardController loaded Company by authenticated Company ID only to set `companyName`; `GlobalModelAttributes` already loads the authenticated User's EAGER Company and supplies the same display value to every MVC view. `dashboard.html` includes `fragments/unified-navbar`, which renders `${companyName}`.
- **Change made:** Removed only DashboardController's CompanyService dependency, name lookup, and model assignment. Kept the authenticated Company ID for the dashboard order query and payment reminder service, and kept the current-user lookup for role checks.
- **Files changed:** `DashboardController.java`, `DashboardControllerTest.java`, architecture overview/backend rules, dashboard test matrix/progress, paired branch guide, and this playbook.
- **README impact:** None; this only removes a duplicate internal read and preserves existing rendering.
- **Tests run and results:** `mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=DashboardControllerTest,GlobalModelAttributesTest" test` — Pass, 6 tests, 0 failures/errors/skips.
- **Before/after query evidence:** Source inspection confirms the controller previously called `CompanyService.getCompanyById`, which delegates to `CompanyRepository.findById`; that explicit lookup is removed. Tenant-scoped order and payment operations remain. No runtime SQL capture was performed, so one fewer repository call is confirmed at source level; actual SQL/query-count reduction is not runtime-measured.
- **Neon transfer comparison (period):** Not measured; no production database was accessed.
- **Risks or follow-up:** Global company-name behavior is covered by `GlobalModelAttributesTest`; template wiring confirms dashboard includes the shared navbar fragment. The existing global advice still performs its authenticated-user resolution.
- **Commit:** Not committed (explicitly deferred).

### 2026-12-05 — Phase 4.2 remove duplicate Vendor PO initial load
- **Problem confirmed:** Loading `/vendors#vendor-po` activated the Bootstrap tab, whose `shown.bs.tab` listener loaded the PO list, and the hash handler also called the same loader directly.
- **Change made:** Removed only the direct hash-handler loader call. `tab.show()` continues to trigger the shared tab event; direct URL navigation and normal tab revisits retain their prior behavior.
- **Files changed:** `vendors/list.html`, `VendorListRequestFlowTemplateTest.java`, paired `db_optimize_3.1` branch/testing guides, and this playbook.
- **Tests run and results:** `mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=VendorListRequestFlowTemplateTest" test` — Pass, 1 test, 0 failures/errors/skips. `git diff --check` — Pass; only the pre-existing local properties CRLF warning appeared.
- **Before/after request behavior:** Before: two initial `GET /vendor/pos/list-ajax?page=0` requests on hash navigation. After: one expected from `shown.bs.tab`; browser Network confirmation pending.
- **Database/network impact:** Expected to remove one redundant paginated PO request path (page query, item-summary batch, possible count query) and one fragment response for hash navigation. Runtime query and transfer impact not measured.
- **README impact:** None; internal request-flow correction only.
- **Commit:** Not committed.

### 2026-12-05 — Phase 4.3 Vendor PO terms settings cache
- **Problem confirmed:** The Vendor PO modal issued `GET /vendor/pos/terms-conditions` on every opening; the endpoint reads the authenticated Company's settings.
- **Change made:** Added page-memory cache and a shared in-flight promise. Failed reads remain retryable. Successful saves replace cached values; failed saves do not change them. No storage, backend, schema, or dependency changes.
- **Files changed:** `vendors/list.html`, `VendorPoTermsCacheTemplateTest.java`, UI design rules, paired `db_optimize_3.1` branch/testing guides, and this playbook.
- **Tests run and results:** `mvn "-Dmaven.repo.local=C:\Users\mishr\.m2\repository" "-Dtest=VendorListRequestFlowTemplateTest,VendorPoTermsCacheTemplateTest" test` — Pass, 2 tests, 0 failures/errors/skips. `git diff --check` — Pass; only the pre-existing local properties CRLF warning appeared.
- **Before/after request behavior:** Before: one GET per modal opening. After: one GET on first successful opening; zero additional GETs during the page visit. A failed GET retries next opening; concurrent openings share one in-flight GET.
- **Database/network impact:** Expected to eliminate repeated company settings reads and small JSON responses after first successful fetch. Runtime query and transfer impact not measured.
- **README impact:** None; internal request optimization only.
- **Commit:** Not committed.

### [Date] — [Area]
- **Problem confirmed:**
- **Evidence/baseline:**
- **Change made:**
- **Files changed:**
- **Tests run and results:**
- **Before/after SQL or query-count comparison:**
- **Neon transfer comparison (period):**
- **Risks or follow-up:**
- **Commit:**

---

**Guiding principle:** Measure first, make the smallest safe change, verify SQL and behavior, then measure again. The goal is lower network transfer without compromising correctness, tenant isolation, or production reliability.
