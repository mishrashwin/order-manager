- Vendor PO numbering (VPO-NUM-01): first number and established prefix/three-digit format — `VendorPoServiceTest.createVendorPo_callsSave`.
- Vendor PO numbering (VPO-NUM-02): highest suffix across gaps including LE001–LE011 and LE013 -> LE014, Company/prefix isolation, deleted allocations, and concurrent distinct allocation — opt-in `VendorPoNumberSequencePostgresTest`.
- Vendor PO numbering (VPO-NUM-03): revision retains its PO number without sequence allocation — `VendorPoServiceTest.createRevision_keepsPriorVersionAndCopiesDraft`.
- VPO-19 Company and Vendor entities include state field (VARCHAR(100)) for GST state comparison; Flyway migration V26 adds these columns to existing tables
- VPO-18 IndianState enum provides all 37 Indian states/union territories with GST codes (e.g., Maharashtra="27", Gujarat="24") and display names, with lookup methods romCode() and romDisplayName() (case-insensitive)
- VPO-17 PDF template conditionally displays CGST+SGST rows when isIntraState=true, displays IGST row when isIntraState=false, and shows subtotal/finalTotal in all cases
- VPO-16 VendorPdfService.generatePdf() determines intra-state (CGST+SGST) vs inter-state (IGST) by comparing company and vendor states using IndianState enum (exact match), defaults to IGST when states are null, and passes isIntraState, igst to template context
- VPO-20 VendorPdfService.generatePdf() renders a valid PDF when the optional Vendor PO items collection is null, treating it as empty
- VPO-TNC-01 POST `/vendor/pos/terms-conditions` with `termsConditionsEnabled=true` saves the terms and enabled state
- VPO-TNC-02 POST without `termsConditionsEnabled` succeeds and persists disabled state (safe missing-parameter behavior)
- VPO-TNC-03 POST with `termsConditionsEnabled=false` preserves disabled state and reloads it as false

# Dashboard urgent notifications

| ID | Scenario | Coverage |
|---|---|---|
| DASH-01 | Build urgent notifications from the tenant-scoped inclusive date-range dashboard order list without a second urgent-order repository query | `DashboardControllerTest.dashboard_derivesUrgentNoticesFromDateFilteredOrders`, `OrderServiceTest.getUrgentOrdersFromOrders_filtersCutoffAndFinalStatuses` |
| DASH-02 | Retain orders at selected date-range boundaries and delivery dates through the inclusive seven-day cutoff; exclude later delivery dates, null delivery dates, and all final statuses; handle empty results | `DashboardControllerTest.dashboard_keepsOrdersAtSelectedDateRangeBoundaries`, `DashboardControllerTest.dashboard_emptyDateRange_hasNoUrgentNotifications`, `OrderServiceTest.getUrgentOrdersFromOrders_filtersCutoffAndFinalStatuses`, `OrderServiceTest.getUrgentOrdersFromOrders_emptyInputReturnsEmpty` |
| DASH-03 | Load only dashboard scalar fields and batch item names/quantities for returned tenant/date IDs; skip batch query for empty date ranges | `OrderServiceTest.getDashboardOrdersByCompanyIdAndDateRange_batchesItemSummaries`, `OrderServiceTest.getDashboardOrdersByCompanyIdAndDateRange_emptyOrdersSkipsBatchQuery` |
| DASH-04 | Preserve urgent eligibility, inclusive cutoff, final-status exclusion, and ascending delivery order on dashboard DTOs | `OrderServiceTest.getUrgentDashboardOrders_preservesEligibilityAndOrdering` |
| DASH-05 | DashboardController leaves shared `companyName` to `GlobalModelAttributes`; dashboard renders the shared navbar that consumes it | `DashboardControllerTest.dashboard_doesNotOverrideGlobalCompanyName`, `DashboardControllerTest.dashboardTemplateUsesSharedNavbarForGlobalCompanyName`, `GlobalModelAttributesTest.cachesResolvedCompanyNameAndGreetingPerRequest` |
# Vendor Bulk Upload Parsing

| ID | Scenario | Coverage |
|---|---|---|
| VBU-01 | Parse all seven Vendor Data columns, normalize whitespace, preserve formatted numeric values, and skip blank rows | `VendorBulkUploadServiceTest.parseVendorRows_mapsColumnsAndSkipsBlankRows` |
| VBU-02 | Reject a workbook without the Vendor Data worksheet | `VendorBulkUploadServiceTest.parseVendorRows_missingDataSheet_throwsIOException` |
| VBU-03 | Omit the unchanged sample row while retaining actual vendor rows and ignoring blank rows | `VendorBulkUploadServiceTest.parseVendorRows_excludesTemplateSampleAndKeepsActualVendors` |
| VBU-04 | Return parsed rows in upload JSON without invoking vendor persistence | `VendorControllerTest.handleBulkUpload_returnsParsedRowsWithoutSavingVendors` |
| VBU-05 | Validate a valid row and report missing required fields individually | `VendorBulkUploadServiceTest.validateVendorRows_allFieldsValid_returnsValidResult`, `validateVendorRows_eachMandatoryFieldMissing_reportsItsError` |
| VBU-06 | Reject invalid email, international phone, GSTIN format, and unsupported state | `VendorBulkUploadServiceTest.validateVendorRows_invalidFormats_reportsErrors` |
| VBU-07 | Preserve multiple errors and independent valid/invalid row statuses | `VendorBulkUploadServiceTest.validateVendorRows_mixedRows_preservesMultipleErrorsAndStatuses` |
| VBU-08 | Detect repeated GSTIN, email, and phone values across uploaded rows, including non-consecutive rows | `VendorBulkUploadServiceTest.validateVendorRows_duplicateGstinAcrossRows_reportsBothRowNumbers`, `validateVendorRows_duplicateEmailWithinFile_reportsFieldError`, `validateVendorRows_duplicatePhoneWithinFile_reportsFieldError`, `validateVendorRows_multipleDuplicateIdentifiers_addsAllErrors` |
| VBU-09 | Detect company-scoped existing GSTIN, email, and phone matches without matching another tenant | `VendorBulkUploadServiceTest.validateVendorRows_existingGstinForCompany_isInvalid`, `validateVendorRows_existingEmailForCompany_isInvalid`, `validateVendorRows_existingPhoneForCompany_isInvalid`, `validateVendorRows_otherCompanyIdentifiers_areNotDuplicates` |
| VBU-10 | Retain Phase 6A field errors alongside duplicate errors and report correct upload counts | `VendorBulkUploadServiceTest.validateVendorRows_duplicateAndFieldErrors_areBothRetained`, `VendorControllerTest.handleBulkUpload_returnsParsedRowsWithoutSavingVendors` |
| VBU-11 | Mark every first and subsequent row in GSTIN/email/phone duplicate groups invalid, preserving original row numbers in a 14-row workbook | `VendorBulkUploadServiceTest.validateVendorRows_fourteenRowWorkbook_marksEveryDuplicateOccurrenceInvalid`, `validateVendorRows_duplicateGstinAcrossRows_reportsBothRowNumbers`, `validateVendorRows_duplicateEmailWithinFile_reportsFieldError`, `validateVendorRows_duplicatePhoneWithinFile_reportsFieldError` |
| VBU-12 | Render preview totals, valid/invalid indicators, full row fields, expandable multi-error content, empty result message, replacement, upload feedback, and CSRF wiring | `VendorBulkUploadPreviewTemplateTest` |
| VBU-13 | Preserve fixed modal controls, 95vw/85vh sizing, two-axis table scrolling, sticky headers, and readable error widths | `VendorBulkUploadPreviewTemplateTest.vendorListStyles_keepPreviewReadableAndScrollable` |
| VBU-14 | Layout upload controls and stacked summary cards in desktop 75:25 columns and size modal from rendered content up to viewport cap | `VendorBulkUploadPreviewTemplateTest.vendorListStyles_keepPreviewReadableAndScrollable` |
| VBU-15 | Register only valid rows through `VendorService`, isolate row failures, preserve row/validation outcomes, and prevent repeated row-number registration | `VendorBulkUploadServiceTest.registerValidVendors_*` |
| VBU-16 | Revalidate the original workbook, derive tenant ID from authenticated context, and return registration result counts | `VendorControllerTest.registerBulkUpload_usesAuthenticatedCompanyAndReturnsRegistrationCounts` |
| VBU-17 | Require explicit registration confirmation and render registered, failed, invalid, and skipped results | `VendorBulkUploadPreviewTemplateTest.vendorListTemplate_containsExplicitRegistrationFlow` |
| VBU-18 | Render every registration row with source row number, distinct statuses, failure reason, and validation errors inside a scrolling table | `VendorBulkUploadPreviewTemplateTest.vendorListTemplate_rendersAllRegistrationOutcomesAndStatuses` |
| VBU-19 | Keep the results scroller bounded to the available viewport, show mutually exclusive registration totals, and collapse/reopen the retained validation preview | `VendorBulkUploadPreviewTemplateTest` |
| VBU-20 | Ignore client-supplied company IDs and use the authenticated tenant during registration | `VendorControllerTest.registerBulkUpload_ignoresClientSuppliedCompanyId` |
| VBU-21 | Assign the authenticated Company entity through VendorService in the bulk persistence path; keep other-tenant GSTIN/email/phone values out of duplicate results | `VendorBulkUploadServiceTest.registerValidVendors_persistsVendorUnderAuthenticatedCompany`, `validateVendorRows_otherCompanyIdentifiers_areNotDuplicates` |
| VBU-22 | Reject null/empty uploads, unsupported suffixes, and files above the configured byte limit before parsing; return a controlled resolver size error | `VendorControllerTest.handleBulkUpload_rejectsInvalidFileInputsBeforeParsing`, `VendorControllerTest.maxUploadSizeExceeded_returnsControlledBulkUploadError` |
| VBU-23 | Require readable OOXML content regardless of MIME type and reject renamed CSV/corrupt files | `VendorControllerTest.handleBulkUpload_rejectsCsvContentWithExcelMimeType`, `VendorBulkUploadServiceTest.parseVendorRows_nonOoxmlContent_rejectsSpoofedWorkbook` |
| VBU-24 | Require Vendor Data and all seven ordered, unique headers; accept header case/whitespace variation; reject merged vendor fields | `VendorBulkUploadServiceTest.parseVendorRows_missingDataSheet_throwsIOException`, `parseVendorRows_emptyDataSheet_rejectsWorkbook`, `parseVendorRows_missingMandatoryHeader_rejectsWorkbook`, `parseVendorRows_renamedMandatoryHeader_rejectsWorkbook`, `parseVendorRows_duplicateHeaders_rejectsWorkbook`, `parseVendorRows_normalizesHeaderWhitespaceAndCase`, `parseVendorRows_mergedVendorCells_rejectsWorkbook` |
| VBU-25 | Commit independent vendor rows around a database constraint failure and preserve exact row outcomes | `VendorBulkUploadTransactionIntegrationTest.registerValidVendors_commitsSuccessfulRowsAroundConstraintFailure` |
| VBU-26 | Abort registration on unexpected persistence failures and avoid returning misleading partial success | `VendorBulkUploadServiceTest.registerValidVendors_unexpectedFailurePropagates` |
| VBU-30 | Atomically claim a company/key and workbook fingerprint, replay completed responses for identical uploads, and reject key/fingerprint conflicts | `VendorBulkUploadTransactionIntegrationTest.idempotencyClaims_areCompanyScopedAndReplayFinalResponses`, `VendorControllerTest.registerBulkUpload_completedKeyReplaysStoredResponse` |
| VBU-31 | Resolve simultaneous same-workbook claims through database constraints and isolate identical uploads across companies | `VendorBulkUploadTransactionIntegrationTest.idempotencyClaims_concurrentSameTenantRequestsHaveOneWinner`, `idempotencyClaims_areCompanyScopedAndReplayFinalResponses` |
| VBU-32 | Leave abandoned IN_PROGRESS claims blocked for manual reconciliation, return HTTP 409, and validate migration DDL | `VendorBulkUploadTransactionIntegrationTest.idempotencyClaims_areCompanyScopedAndReplayFinalResponses`, `VendorControllerTest.registerBulkUpload_inProgressKeyReturnsConflict`, `idempotencyMigration_runsOnPostgresCompatibleDatabase` |
| VBU-25 | Ignore blank rows, reject header-only uploads and enforce the configured populated-row limit | `VendorBulkUploadServiceTest.parseVendorRows_mapsColumnsAndSkipsBlankRows`, `parseVendorRows_headersOnly_rejectsWorkbook`, `parseVendorRows_respectsRowLimitAndFormatsNumericPhone` |
| VBU-26 | Reject formulas and unsupported cell types without evaluating formulas; preserve formatted numeric phone digits | `VendorBulkUploadServiceTest.parseVendorRows_formulaCell_rejectsWithoutEvaluatingFormula`, `parseVendorRows_booleanCell_rejectsUnexpectedCellType`, `parseVendorRows_respectsRowLimitAndFormatsNumericPhone` |
| VBU-27 | Normalize company/contact casing, email/GSTIN case, phone formatting, state codes, address whitespace, and address line breaks before validation | `VendorBulkUploadServiceTest.parseVendorRows_normalizesImportedFieldsForValidationAndPersistence` |
| VBU-28 | Detect in-file and tenant-scoped GSTIN/email/phone duplicates after normalization, without cross-tenant matches | `VendorBulkUploadServiceTest.validateVendorRows_formattedIdentifiers_areDuplicatesAfterNormalization`, `validateVendorRows_existingGstinForCompany_isInvalid`, `validateVendorRows_existingEmailForCompany_isInvalid`, `validateVendorRows_existingPhoneForCompany_isInvalid`, `validateVendorRows_otherCompanyIdentifiers_areNotDuplicates` |
| VBU-29 | Produce the same normalized validation results on repeat parsing, and revalidate changed workbook content during registration | `VendorBulkUploadServiceTest.validateVendorRows_previewAndRegistrationParsing_areConsistent`, `VendorControllerTest.registerBulkUpload_revalidatesChangedWorkbookAfterPreview` |
# Vendor bulk upload audit UI regression coverage
- Admin dashboard exposes its original tile layout, and the Vendor Management tile opens a dedicated page containing only recent upload history and unresolved uploads; those sections are absent from the general vendor list.
- Persisted result viewing opens the modal before rendering, ensuring the results layout is measured while visible; the modal renders summary counts and row-level validation/registration errors.
# Vendor PO immediate SENT safety guard

| Case | Behavior | Automated coverage |
|---|---|---|
| VPO-16 | DRAFT Vendor PO update remains allowed | `VendorPoServiceTest.updateVendorPo_updatesExistingPo` |
| VPO-17 | SENT, APPROVED, REJECTED, and RECEIVED updates fail before persistence | `VendorPoServiceTest.updateVendorPo_rejectsEveryNonDraftStatusWithoutSaving` |
| VPO-18 | Cross-tenant PO update is rejected by company-scoped lookup | `VendorPoServiceTest.updateVendorPo_rejectsPoOutsideAuthenticatedCompany` |
| VPO-19 | MVC update never resets status and renders a controlled rejection for SENT edits | `VendorPoControllerTest.update_draftPoUpdatesWithoutChangingStatus`, `update_rejectedSentPoReturnsFormError` |

# Company Address management

| Case | Behavior | Automated coverage |
|---|---|---|
| CAD-01 | Create under authenticated Company, assign missing defaults, derive GST state code, and allow duplicate GSTIN values | `CompanyAddressServiceTest.createAddress_assignsMissingDefaultsAndCompanyOwnership`, `createAddress_allowsDuplicateGstinValues` |
| CAD-02 | Edit address details without changing Company ownership | `CompanyAddressServiceTest.updateAddress_preservesCompanyOwnership` |
| CAD-03 | Set Bill To and Ship To independently; one address can carry both roles | `CompanyAddressServiceTest.setDefaultBillTo_keepsAddressEligibleForBothRoles`, `setDefaultShipTo_updatesOnlyShipToRole` |
| CAD-04 | Activate/deactivate without losing fields; require explicit reassignment of all default roles | `CompanyAddressServiceTest.activateAddress_preservesFieldsWithoutAssigningDefaults`, `deactivateAddress_marksNonDefaultInactive`, `deactivateAddress_rejectsCurrentDefault`, `deactivateAddress_rejectsDualDefaultUntilBothRolesAreMoved` |
| CAD-05 | Reject cross-company reads and mutations and required-field validation failures | `CompanyAddressServiceTest.addressOperations_rejectAddressOutsideAuthenticatedCompany`, `createAddress_rejectsInvalidFormAtServiceBoundary`, `CompanyAddressControllerTest.create_missingRequiredFieldsReturnsValidationErrors` |
| CAD-06 | Render management form, confirm create/default feedback, and restrict routes to ADMIN | `CompanyAddressControllerTest` |
| CAD-07 | Backfill existing Company fields and active defaults; add optional Drug License column | `CompanyAddressMigrationPostgresTest.v32_backfillsLegacyAddressAndActiveDefaults`; V32/V33 applied to configured PostgreSQL |
| CAD-08 | Company Details shows current active Bill To and its GSTIN, with legacy GSTIN compatibility fallback | `AdminControllerTest.viewCompany_displaysActiveBillToAddress`, `viewCompany_usesLegacyGstinCompatibilityFallback`, `CompanyAddressServiceTest.getDefaultBillToAddress_usesTenantAndActiveDefaultQuery` |

# Vendor PO consolidated phases 2–8
- PO addresses: default and explicit active address selection, inactive/cross-company address rejection, Buyer GSTIN precedence, Drug License snapshot, issue-time active check, and preservation after source edits.
- Financials: explicit charge treatment, missing rate failures, line pricing unit, item delivery date, intra-state CGST/SGST, inter-state IGST, decimal totals, and paisa words.
- Terms/revisions: Company-scoped settings, PO override snapshots, prior issued PDF stability, new DRAFT revision, deletion restore, and tenant-scoped history.
- PDF: snapshot-only buyer/vendor/address/terms rendering, persisted tax totals, financial charges, address Drug License fields, and no live entity dependency.

## Vendor PO product table and PDF layout
- Verify create, edit, and dynamically added product rows align under labeled Product, HSN, Qty, Unit, Price per, Unit price, GST, Amount, and Action columns.
- Verify form values and calculations remain intact, with exactly one product Unit field/column; Price per remains a separate pricing basis.
- Verify generated PO PDF renders one Unit column, omits the separate Pricing Unit column, and places an item-specific delivery date on a separate line beneath its product name.
- Verify item and summary values use Indian grouping, fixed two decimals, right-aligned columns, and fit values through ₹100 crore without clipping or merging GST Amt / Amount cells.
- Verify PDF item-column widths are calculated from the longest rendered values, sum to 100%, retain a readable minimum Product width, and show visible separators between HSN, Qty, Unit, and financial cells.
- Verify Vendor PO PDF item headings are centered and the row-number heading is `Sr No.`; quantities use Indian grouping without insignificant zeros, and GST percentage values include `%`.
- Verify the summary displays `₹` before subtotal, freight, packing, applicable CGST/SGST or IGST rows, and total.
- Verify a persisted quantity such as `10.000` renders as `10`, with Unit immediately following Qty; meaningful fractional legacy digits remain visible without trailing zeros.
- Verify item values exceeding their database numeric precision are rejected before persistence with an actionable item-specific message; verify residual persistence constraint failures render a safe generic PO form message without SQL details.
- Verify the global DataIntegrityViolationException fallback redirects PO create/update requests to their forms with a safe flash message, and the generic error response never reflects exception text or request paths.
- Verify a selected PO line Unit overrides Product metadata and remains unchanged after create/update, draft reopen, and PDF rendering; verify Product Unit is used only when the PO line Unit is blank.
- Verify long product descriptions wrap inside the Product column; test intra-state CGST/SGST and inter-state IGST summaries, with amount-in-words matching Grand Total including paise.


## Vendor PO default Terms & Conditions entry point
- Verify Company ADMIN can create/update the Company-wide default Terms & Conditions from the Vendor Purchase Orders list button and that newly saved PO PDFs use the configured default snapshot.
- Verify the PO create/edit form has no terms template selector or per-PO terms editor; delivery terms remain available as a separate field.
- Verify there is no separate Delivery Terms control/page on the PO list; the PO form retains its Delivery terms field.
# Vendor PO list pagination UI regression
- Verify page 2/Next is handled by the persistent parent Vendor page after fragment replacement; the app shell and CSS remain intact and the next page's records render in the PO list container.
- Verify previous/page-number navigation and pagination with a search query preserve the expected page and search state; a failed fragment request must not navigate to an unstyled raw fragment.
- Verify serial numbers use the page offset: with a page size of 10, page 2 starts at 11 and the serial continues correctly on a partial last page.
- Verify the Vendor, Order, and Client list row numbers continue across pages using their existing ten-row page size.

# Vendor PO tenant-wide search
- Verify search is sent to the server from the persistent Vendor page and returns matches across all current PO pages before paging, including matches by PO number, vendor name, or product name.
- Verify the query is restricted to the authenticated Company, excludes superseded revisions, retains the term while paging, and blank/cleared search restores all current tenant POs.
# Order create/edit Product price binding
- Create with a 5% GST Product and submitted pre-GST line price; verify the saved line retains the submitted base price and order total is inclusive of 5% GST.
- Edit with a submitted base price; verify the update uses the form value and derives its total using the selected Product's current GST.
- Reject forged Product IDs from another Company through the authenticated Company-scoped lookup; verify no order save occurs.
- Cover zero/missing GST and legacy rows without `pre_gst_unit_price`. Legacy reconstruction uses current Product GST, so changing the Product rate can change the displayed base price; OrderItem does not snapshot historical GST percentage.

# Tenant-scoped Client, Product, and Vendor edit forms
- Verify Client, Product, and Vendor edit GET handlers derive the current company from `SecurityContextHelper` and call company-scoped lookups.
- Verify an owned record retains the existing edit view, form model, and allowed `returnTo` behavior.
- Verify a foreign or missing record redirects to its collection route without exposing the entity in the model or loading related form data.
- Cover scoped service lookups for Client and Vendor (owned result and foreign no-result); Product uses the existing scoped service lookup.

# Tenant ownership on Client, Product, and Vendor POST submissions
- Verify same-company create and update retain existing normalization, validation, redirect, and form behavior.
- Submit foreign and nonexistent Client, Vendor, and Product IDs; verify the service rejects them before repository save and the controller returns its existing form view with a readable error.
- For Product create and update, verify Vendor IDs are resolved within the authenticated Company; reject foreign and missing Vendors before saving, while preserving nullable Vendor behavior where supported.
- Verify updates apply editable fields to the company-scoped entity and preserve Company ownership and server-managed fields. Verify rejected submissions leave foreign records and associations unchanged.

# Dashboard and Orders filtering
- Verify Dashboard defaults to the inclusive previous-month-through-today `orderDate` range, retains selected dates in its URL, and passes those same results to urgent-order notifications while retaining projection plus batched item loading.
- Verify Orders passes absent dates as null and returns all company orders through page-size-10 database pagination; include another tenant with matching records and verify tenant isolation.
- Verify Orders optional date boundaries are inclusive; search works both without dates and with dates; pagination retains active search/date parameters and applies filters from page zero.
- Verify one-sided and inverted date ranges produce clear validation, without silently applying a month default.
- Verify deterministic `createdAt DESC NULLS LAST, id DESC` ordering for ties and legacy nulls; no Dashboard all-history entity query is introduced.
- Verify Orders renders Created On from the current paginated row as `dd MMM yyyy HH:mm`, shows an em dash for NULL creation timestamps, leaves Order Date unchanged, and indicates newest-first ordering without adding a query or changing pagination.
- E2E method `CoreModulesReadOnlyE2EIT.ordersCreationOrderingAndMalformedDates_areStableAndHandled` asserts known UTC Created On display strings for newest, tied, and older timestamps and `—` for legacy NULL values.
- `OrderCreatedAtDisplayFormatterTest` verifies the configured Asia/Kolkata conversion (+05:30), a date-boundary rollover, and NULL fallback; the Orders E2E verifies the existing UTC creation-time ordering with tied and NULL values.
- Verify per-section query state restores on refresh, navigation, and browser history; explicit URL values take precedence; Dashboard reset clears saved state and requests the backend month default; Orders Reset Date Range clears dates while preserving search, and Clear Search remains separate.
- Verify invalid or partial Orders date ranges fall back to all history with date and search model values cleared so the controls agree with the actual query.
- Verify malformed ISO date parameters are caught by the Orders filter fallback, which clears date/search values and renders a validation message instead of returning an unhandled error.
- Playwright regression `CoreModulesReadOnlyE2EIT.dashboardCustomRange_survivesClientsVendorsRefreshAndIndependentOrdersFilters` covers Dashboard → Clients/Vendors → Dashboard, refresh, Orders filter independence, URL/storage state, displayed orders, and Dashboard reset.
- Playwright regressions `CoreModulesReadOnlyE2EIT.ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination` and `ordersCreationOrderingAndMalformedDates_areStableAndHandled` cover Orders state restoration through Clients/Vendors and refresh, filtered page two, deterministic created-time ordering with ties/nulls, and malformed dates.
- Pagination audit cases `OrderServiceTest.searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields` and `OrderListPaginationRepositoryTest` verify the active list query paths, filter combinations, page ID batching, tenant boundaries, SQL pagination, summary behavior, and page/sort boundaries. See the paired 2026-12-20 pagination audit testing guide for results and limits.
- Verify Order `@PrePersist` initializes UTC `createdAt` through MVC/service/REST persistence and later updates preserve the original instant. PostgreSQL V40 backfill uses earliest same-company `CREATED` activity and leaves unmatched legacy orders NULL.

## Orders list service contract tests

| ID | Scenario | Coverage |
|---|---|---|
| ORD-LIST-01 | Tenant-scoped Orders list uses `OrderService.searchOrderList(...)` and passes `OrderListRow` values to the template | `OrderControllerTest.listOrders_success_defaultsToAllOrderHistory`, `OrderServiceTest.searchOrderList_withoutDates_returnsTenantHistory` |
| ORD-LIST-02 | Date and search filters reach the list service; invalid or malformed filters clear stale controls and fall back to page-zero history | `OrderControllerTest.listOrders_withDateRange_passesRangeToSearchService`, `listOrders_invalidPartialDates_clearsControlsAndResetsPage`, `listOrders_malformedDate_clearsControlsAndReturnsAllHistory`, `OrderServiceTest.searchOrderList_invalidDateRange_failsClearly` |

## Vendor PO Company header address snapshots

| ID | Scenario | Coverage |
|---|---|---|
| VPO-HDR-01 | New PO captures the authenticated Company's complete Company.address separately from default Bill To/Ship To snapshots | `VendorPoServiceTest.createVendorPo_callsSave` |
| VPO-HDR-02 | Changing Bill To or Ship To does not replace the Company header or the other location snapshot | `VendorPoServiceTest.updateVendorPo_changingBillToKeepsHeaderAndShipToIndependent`, `updateVendorPo_changingShipToKeepsHeaderAndBillToIndependent` |
| VPO-HDR-03 | Editing Company.address persists through the existing Company edit workflow without rewriting PO Bill To/Ship To snapshots | `CompanyServiceTest.updateCompany_shouldUpdateAllFieldsSuccessfully`, `AdminControllerTest.updateCompany_shouldUpdateCompanyDetailsSuccessfully`, `VendorPoServiceTest.updateVendorPo_companyAddressChangeDoesNotReplaceLocationSnapshots` |
| VPO-HDR-04 | Revisions clone the independent header snapshot while preserving Bill To, Ship To, and the issued source record | `VendorPoServiceTest.createRevision_keepsPriorVersionAndCopiesDraft` |
| VPO-HDR-05 | PDF uses the Company header snapshot on the first and Terms pages and keeps Bill To/Ship To bound to their snapshots | `VendorPdfServiceSnapshotTest.rendersFromPersistedSnapshotValues`, `VendorPdfServiceIntegrationTest.generatePdf_rendersIndependentCompanyAndLocationAddressesOnBothPages` |
| VPO-HDR-06 | V41 backfills only available Company addresses onto drafts and leaves issued PDF bytes and existing location snapshots unchanged | `VendorPoMigrationPostgresTest.v41_backfillsDraftHeaderAddressWithoutChangingIssuedPdf` |

# Authenticated session heartbeat

| ID | Scenario | Coverage |
|---|---|---|
| SESSION-01 | Existing authenticated session receives 204 without CSRF; response is no-store | `SecurityConfigCsrfTest.heartbeat_authenticatedExistingSession_returnsNoContentWithoutCsrf` |
| SESSION-02 | Anonymous heartbeat returns 401, does not redirect, and creates no HTTP session | `SecurityConfigCsrfTest.heartbeat_anonymous_returnsUnauthorizedWithoutCreatingSessionOrRedirecting` |
| SESSION-03 | Unauthenticated protected dashboard retains login redirect | `SecurityConfigCsrfTest.protectedDashboard_anonymousStillRedirectsToLogin` |
| SESSION-04 | Dev, QA, and production keep 30-minute timeout, browser-session cookie, HttpOnly, and expected Secure | `SessionCookieProfileConfigurationTest.runtimeProfiles_keepTimeoutAndCookieSecurityWithoutPersistentMaxAge` |
| SESSION-05 | Active, idle/resumed, 401 notification/form retention, logout stop, tenant and OWNER layouts | `AuthenticationE2EIT` |
| SESSION-06 | Invalidated session cookie is treated as anonymous and gets heartbeat-specific 401 | `SecurityConfigCsrfTest.heartbeat_invalidatedSessionReturnsUnauthorized` |
# Global exception JSON serialization

| ID | Scenario | Coverage |
|---|---|---|
| GEH-01 | Serialize generic HTTP 500 body with plain Jackson; assert textual parseable timestamp and expected status/error/message fields | `GlobalExceptionHandlerTest.genericFailureSerializesSafeJsonWithoutExposingExceptionOrRequestPath` |
| GEH-02 | Ensure generic exception message, exception class, stack/cause details, and request path are absent from serialized JSON | `GlobalExceptionHandlerTest.genericFailureSerializesSafeJsonWithoutExposingExceptionOrRequestPath` |
