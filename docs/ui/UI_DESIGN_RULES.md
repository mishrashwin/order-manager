# UI DESIGN RULES

## PURPOSE
This document defines the **authoritative UI design patterns** for the Order Manager system. It ensures consistency, maintainability, and modern UX across all Thymeleaf templates.

Violation of any rule → **DO NOT MERGE**

---

# 1. UI STACK & PRINCIPLES

## 1.1 Core Stack
- **Framework**: Spring MVC + Thymeleaf (server-rendered, no SPA)
- **CSS Framework**: Bootstrap 5.3
- **Icons**: Bootstrap Icons
- **JavaScript**: Minimal, page-specific only

## 1.2 Design Principles
- Keep server-side rendering for first load
- Minimize JavaScript bundles
- Prefer Bootstrap utilities over custom CSS
- Reuse shared components and fragments
- Maintain consistent visual system across all pages

## 1.3 Performance Guardrails
- Keep first render server-side
- Avoid runtime-heavy JS
- Load JS only where needed
- Defer non-critical scripts
- Keep payloads small

---

# 2. CSS ORGANIZATION

## 2.1 Shared CSS Location
All shared styles go in: `src/main/resources/static/css/style.css`

## 2.2 Design Tokens
Use CSS custom properties in `:root` for consistency:
```css
:root {
    --om-primary: #0d6efd;
    --om-secondary: #6c757d;
    --om-success: #198754;
    --om-danger: #dc3545;
    --om-warning: #ffc107;
    --om-border-radius: 0.375rem;
    --om-box-shadow: 0 0.125rem 0.25rem rgba(0, 0, 0, 0.075);
}
```

## 2.3 Page-Specific Scoping
Scope page-specific styles to avoid side effects:
```css
.dashboard-page { /* dashboard-specific styles */ }
.client-form-page { /* client form-specific styles */ }
```

## 2.4 Shared Component Classes
Define reusable classes for common UI patterns:
- `.om-list-toolbar` - List page toolbar
- `.om-list-toolbar-row` - Toolbar row layout
- `.om-list-actions` - Action buttons container
- `.om-list-search-input` - Search input styling
- `.om-sortable` - Sortable table headers
- `.om-action-group` - Grouped action buttons
- `.om-date-range` - Date range picker styling
- `.om-status-pill-*` - Status badge variants

## 2.5 Avoid Inline Styles
**NEVER** add inline `<style>` blocks in templates. Move to shared CSS instead.

---

# 3. THYMELEAF PATTERNS

## 3.1 Global Model Attributes
`GlobalModelAttributes` (`@ControllerAdvice` in `config/`) injects these into every view for authenticated users:
- `companyName` - Current company name
- `navbarGreetingName` - Greeting name for navbar

**CRITICAL RULE**: Do **not** re-set these attributes in new controllers. They are automatically available.

## 3.2 Fragment Reuse
Use shared fragments for repeated UI:
- `fragments/unified-navbar.html` - Navigation bar
- `fragments/footer.html` - Page footer
- `fragments/table-utils.html` - Table utilities (sort, search, filters)
- `fragments/form-actions.html` - Form action buttons

## 3.3 Template Organization
- `templates/{feature}/list.html` - List views
- `templates/{feature}/form.html` - Create forms
- `templates/{feature}/form-edit.html` - Edit forms
- `templates/{feature}/view.html` - Detail views
- `templates/{feature}/pdf/{template}.html` - PDF templates

---

# 4. LIST PAGE PATTERNS

## 4.1 Standard List Page Structure
```html
<div class="om-list-toolbar">
    <div class="om-list-toolbar-row">
        <!-- Search -->
        <div class="om-list-search-input">
            <input type="text" class="form-control" placeholder="Search...">
        </div>
        
        <!-- Filters -->
        <div class="om-date-range">
            <!-- Date range inputs -->
        </div>
        
        <!-- Actions -->
        <div class="om-list-actions">
            <a href="/feature/create" class="btn btn-primary">Add New</a>
        </div>
    </div>
</div>

<!-- Table -->
<table class="table table-hover">
    <thead>
        <tr>
            <th class="om-sortable" data-sort="name">Name</th>
            <th class="om-sortable" data-sort="status">Status</th>
            <th>Actions</th>
        </tr>
    </thead>
    <tbody>
        <tr th:each="item : ${items}">
            <td th:text="${item.name}"></td>
            <td>
                <span class="badge om-status-pill-active" th:text="${item.status}"></span>
            </td>
            <td>
                <div class="om-action-group">
                    <a th:href="@{/feature/{id}(id=${item.id})}" class="btn btn-sm btn-outline-primary">View</a>
                    <a th:href="@{/feature/{id}/edit(id=${item.id})}" class="btn btn-sm btn-outline-secondary">Edit</a>
                </div>
            </td>
        </tr>
    </tbody>
</table>
```

Admin subpages should place a `Back to Admin Panel` link beside the page heading inside
`.content-header`. Use `.unified-card` and `.unified-table` for administrative tables, with a
scoped page class for any page-specific spacing or responsive adjustments.

For JavaScript-generated text in templates, use `\uXXXX` escapes for non-ASCII punctuation and
HTML entities for static punctuation so labels remain correct if response decoding differs.

## 4.2 Status Badge Classes
Use Bootstrap badge classes with custom variants:
- `.om-status-pill-active` - Green for active status
- `.om-status-pill-inactive` - Gray for inactive status
- `.om-status-pill-pending` - Yellow for pending status
- `.om-status-pill-final` - Blue for final/completed status

## 4.3 AJAX Bulk Upload Preview
- Keep upload previews in a responsive Bootstrap modal or an equivalent feature section.
- On desktop, place compact upload controls and vertically stacked summary cards in a 75:25 grid; stack them on narrow screens.
- Show total, valid, and invalid counts before the row table; retain every parsed row with its source row number.
- Use green and red Bootstrap status indicators for valid and invalid rows.
- Size the modal to its rendered preview content up to the viewport cap, keeping modal controls fixed while a bounded preview area scrolls vertically and horizontally; use a minimum table width, sticky headers, and readable error-column width.
- Group row-specific validation messages in expandable details, visually distinguishing duplicate errors.
- Build dynamic preview content with DOM nodes and `textContent` to avoid interpreting uploaded data as HTML.
- Preserve the configured CSRF header and same-origin credentials for MVC AJAX uploads.
- For bulk registration, disable the submit control immediately and retain the same request idempotency key across uncertain network retries; generate a new key only when the selected workbook changes.
- Keep registration audit history and unresolved upload reconciliation on the dedicated Vendor Management page linked from the Admin Dashboard; do not place administrative audit tables in the general vendor list.
- Load persisted registration details only after the Bootstrap modal is visible so dynamic result sizing uses measurable layout dimensions. Show loading and controlled error states in the modal instead of opening an empty dialog.

---

# 5. FORM PAGE PATTERNS

## 5.1 Standard Form Structure
```html
<form th:action="@{/feature/save}" th:object="${dto}" method="post">
    <!-- CSRF token automatically included -->
    
    <div class="mb-3">
        <label for="name" class="form-label">Name</label>
        <input type="text" class="form-control" id="name" th:field="*{name}" required>
        <div class="invalid-feedback" th:if="${#fields.hasErrors('name')}" th:errors="*{name}"></div>
    </div>
    
    <div class="mb-3">
        <label for="email" class="form-label">Email</label>
        <input type="email" class="form-control" id="email" th:field="*{email}" required>
        <div class="invalid-feedback" th:if="${#fields.hasErrors('email')}" th:errors="*{email}"></div>
    </div>
    
    <div class="om-action-group">
        <button type="submit" class="btn btn-primary">Save</button>
        <a href="/feature/list" class="btn btn-secondary">Cancel</a>
    </div>
</form>
```

## 5.2 Error Handling
Use Bootstrap validation classes:
- `.is-invalid` - Invalid input styling
- `.invalid-feedback` - Error message display
- `.d-block` - Force display of feedback

Example:
```html
<div class="mb-3">
    <label for="mobile" class="form-label">Mobile</label>
    <input type="tel" class="form-control" 
           id="mobile" 
           th:field="*{mobile}"
           th:classappend="${mobileError} ? 'is-invalid' : ''">
    <div class="invalid-feedback d-block" th:if="${mobileError}" th:text="${mobileError}"></div>
</div>
```

## 5.3 Dynamic Row Addition
For repeated product entry rows with several related fields, use a semantic table with visible column headings and a horizontally scrollable wrapper on narrow viewports. Keep each row aligned with the same columns, including client-generated rows. Place secondary per-item fields such as delivery date beneath the product selector when that improves scanning; do not stack unrelated fields in an unlabeled narrow grid cell.

For forms with dynamic rows (e.g., PO line items):
- Use JavaScript to add/remove rows
- Maintain proper Thymeleaf field naming for binding
- Example: Vendor PO form with dynamic item rows

## 5.4 Header Field Layout Optimization
For related header fields (e.g., Customer Name + PO Number), combine into single row with appropriate column ratios:
- Use Bootstrap grid system (`row` + `col-md-*`)
- Apply space-efficient ratios based on field importance (e.g., 3:1 for primary:secondary fields)
- Maintain all existing functionality (validation, helper buttons, error messages)
- Example: Order form header with Customer Name (col-md-9) and PO Order No (col-md-3)

```html
<div class="row mb-4">
    <div class="col-md-9">
        <label class="form-label">Customer Name</label>
        <select class="form-select">...</select>
    </div>
    <div class="col-md-3">
        <label class="form-label">PO/Order No</label>
        <input type="text" class="form-control">
    </div>
</div>
```

## 5.5 Entity Selection with Quick Add
For forms that require selecting an entity (Client, Vendor, Product), provide a quick-add button in the input-group:
- Wrap select in Bootstrap `input-group`
- Add button with link to entity creation form
- Include `returnTo` parameter to redirect back after creation
- Add JavaScript handler to save draft before navigating away
- Include helper text for user guidance
- Example: Vendor PO form with "Add Vendor" button

```html
<div class="input-group">
    <select class="form-select form-control-custom" th:field="*{vendor.id}" required>
        <option value="">-- Select Vendor --</option>
        <option th:each="vendor : ${vendors}"
                th:value="${vendor.id}"
                th:text="${vendor.companyName}">
        </option>
    </select>
    <a id="addVendorLink" class="btn btn-outline-success"
       th:href="@{/vendors/new(returnTo=${vendorPo.id == null ? '/vendor/pos/new' : '/vendor/pos/' + vendorPo.id + '/edit'})}">
        <i class="bi bi-plus-circle"></i> Add Vendor
    </a>
</div>
<small class="form-text text-muted">If the desired vendor is missing, click "Add Vendor".</small>
```

```javascript
// Save draft before navigating away
const addVendorLink = document.getElementById('addVendorLink');
if (addVendorLink) {
    addVendorLink.addEventListener('click', function (e) {
        e.preventDefault();
        saveDraft();
        window.location.href = this.href;
    });
}
```

---

# 6. DASHBOARD PATTERNS

## 6.1 Drag-and-Drop Status Board
Dashboard uses Sortable.js for drag-and-drop status updates:
```javascript
// Initialize Sortable
new Sortable(document.getElementById('order-board'), {
    animation: 150,
    onEnd: function(evt) {
        // Persist status change via API
        const orderId = evt.item.dataset.orderId;
        const newStatus = evt.to.dataset.status;
        axios.patch(`/api/orders/${orderId}`, { status: newStatus });
    }
});
```

## 6.2 Status Update API
- Endpoint: `PATCH /api/orders/{id}`
- Payload: `{ status: '<ENUM_NAME>' }`
- Status values must be enum names (`OrderStatus.name()`)
- UI reverts card if PATCH fails

## 6.3 Date Range Defaults and Filter State
- Dashboard defaults to the past month through today and its reset action restores that range.
- Orders defaults to all paginated history with empty date controls; Reset Date Range clears only dates and retains search, while Clear Search is separate.
- Keep each page's URL query as its canonical state. Preserve Dashboard and Orders filters independently across navigation and browser history; explicit URL parameters take precedence over stored section state.
- JavaScript required by a Thymeleaf `th:replace` fragment must be inside the selected fragment root (or included through a separate fragment); sibling script elements are omitted when only the fragment is rendered.
- Date filters use business `orderDate`; creation timestamps control newest-first ordering only.
- The Orders table labels its creation timestamp `Created On`, displays `dd MMM yyyy, HH:mm 'IST'` converted from UTC using `app.display.time-zone` (default `Asia/Kolkata`), and uses an em dash when legacy `createdAt` is NULL. Keep the Order Date column as the business date and show a subtle newest-first cue with Created On.

---

# 7. AUTH PAGE PATTERNS

## 7.1 Login Page Layout
- Use split layout on desktop (left: branding, right: form)
- Centered layout on mobile
- Right-side placement for login form to match company registration

## 7.2 Auth Page Classes
```html
<body class="auth-page auth-page-split auth-login-right">
```

## 7.3 Mobile Responsiveness
```css
@media (max-width: 768px) {
    .auth-page-split {
        flex-direction: column;
    }
    .auth-login-right {
        justify-content: center !important;
        padding-right: 0 !important;
    }
}
```

---

# 8. JAVASCRIPT USAGE

## 8.1 Minimal JS Principle
Only use JavaScript when necessary:
- Dashboard drag-and-drop (Sortable.js)
- AJAX status updates (axios)
- Dynamic form row addition
- Real-time calculations (e.g., PO totals)

## 8.2 Library Usage
- **Sortable.js** - Drag-and-drop on dashboard
- **axios** - AJAX requests for API endpoints
- **Tom Select** (optional) - Searchable selects on heavy forms
- **Chart.js** (optional) - Only on pages that truly need charts

## 8.3 Script Placement
Load scripts at the end of body or defer:
```html
<script defer src="/js/dashboard.js"></script>
```

For authenticated session activity, load one dedicated deferred script through the shared authenticated navbar. Track real user interaction and skip hidden tabs; do not add per-feature heartbeat code. On 401, show an in-page notice without redirecting, reloading, or clearing form fields/sessionStorage drafts.

---

# 9. PDF TEMPLATES

## 9.1 PDF Template Location
`src/main/resources/templates/{feature}/pdf/{template}.html`

## 9.2 PDF Template Patterns
- Use OpenHTMLToPDF for PDF generation
- Pass computed values from service (e.g., GST calculations)
- Format numbers with comma separators
- Handle intra-state (CGST+SGST) vs inter-state (IGST) display

## 9.3 Number Formatting
Use the shared `IndianMoneyFormatter` for Vendor PO monetary values; do not format amounts inside Thymeleaf expressions. Use explicit PDF table column widths and right-aligned numeric cells for financial tables. For Vendor PO item tables, calculate widths from the longest rendered value per column, preserve minimum widths for every field and the Product column, and let short financial values such as Rate give space to longer HSN or quantity values. Keep visible vertical separators between adjacent metadata and financial columns. Allow product descriptions to wrap within their own column.

For Vendor PO PDF item tables, display quantities without insignificant trailing zeros while preserving any meaningful fractional digits from legacy data. Place the Unit column immediately after Qty so the quantity and its unit read together.

Center-align every Vendor PO PDF item-table heading. Label the row-number column `Sr No.`; format Qty values with Indian digit grouping while retaining meaningful fractional digits, and include `%` in rendered GST percentage values.

Show the `₹` symbol beside every Vendor PO PDF summary amount, including subtotal, freight, packing, each applicable GST row, and total.

For Vendor PO product rows, preselect the Product Unit only when it matches an available Unit option. Keep the PO row's selected Unit when submitting and reopening a draft; it overrides Product metadata for that line.

---

# 10. ENFORCEMENT CHECKLIST

Before merge:

- [ ] No inline `<style>` blocks in templates
- [ ] Page-specific styles scoped with page class
- [ ] Shared component classes used for repeated patterns
- [ ] GlobalModelAttributes not re-set in controllers
- [ ] Fragments used for repeated UI elements
- [ ] Bootstrap utilities preferred over custom CSS
- [ ] JavaScript minimal and page-specific only
- [ ] Forms use proper validation classes
- [ ] Status badges use consistent pill classes
- [ ] Mobile responsiveness tested

---

# FINAL RULE

This document is enforceable.

If any guideline is violated:
👉 REJECT PR

## Vendor PO address, commercial, and revision forms
- Tenant-owned choices such as Bill To and Ship To must be selected from server-provided Company-scoped lists; server services remain authoritative for submitted IDs. Company-wide default Vendor PO terms are managed from the list page, not selected or edited per PO. Delivery terms are entered or selected within the PO form.
- Forms must require explicit Included/Excluded and Taxable/Non-taxable charge choices. Show a GST rate field only as required by the chosen treatment and return clear validation feedback when required data is missing.
- Provide a Company ADMIN management control for default PO Terms & Conditions on the Vendor Purchase Orders list. Keep delivery terms in the PO form.
- Show issued revisions as read-only, expose amendment creation as a separate action, and keep DRAFT editing actions limited to the current revision.

## Vendor PO default terms management
- Company-wide default Vendor PO Terms & Conditions are created and edited from the Terms & Conditions control on the Vendor Purchase Orders list. Do not expose duplicate default-term editors or per-PO template selection/editor controls on PO create/edit forms. Keep delivery-term selection separate because it describes delivery logistics rather than legal terms.

## AJAX list pagination
- When a server-rendered fragment is inserted with `innerHTML`, do not rely on scripts inside that fragment for pagination or other event handling; those scripts do not execute. Bind delegated handlers from the persistent parent page and fetch the next fragment into the existing styled container.
- For paginated tables with a continuous serial-number column, calculate each number from the zero-based page offset, page size, and row index so numbering continues across pages.
- Search on a server-paginated AJAX list must be handled by the persistent parent and sent to the server before pagination. Do not apply the generic table utility's current-page-only filter to that search input.

## Page-scoped settings reads
- For settings loaded by a page modal, retain a successful response in page-level JavaScript memory and share an in-flight request so repeated or rapid openings do not repeat the same read.
- Do not cache a failed response; later openings must be able to retry. After a successful save, replace or invalidate the page cache from the submitted values. A failed save must leave the last successful cache intact.
- Keep tenant-specific settings out of persistent browser storage unless a separately reviewed design establishes tenant-safe keys, expiration, and invalidation.
