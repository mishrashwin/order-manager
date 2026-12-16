# Branch: Vendor_Address_Correction

## Intent
Give Vendor Purchase Orders a Company profile header address snapshot independent of Bill To and Ship To, while preserving tenant isolation and issued PDF history.

## Existing flow and scope
`VendorPoServiceImpl` already snapshots Company identity and CompanyAddress Bill To/Ship To values. Before this change, `VendorPdfServiceImpl` supplied Bill To as `buyerAddress`, and the PDF used it for both Company header blocks and Bill To. The existing Company edit page already edits and persists `Company.address`; the Manage Addresses workflow is reserved for Bill To and Ship To.

## Implementation
- Added `VendorPoCompanyAddressSnapshot` and `VendorPo.companyAddressSnapshot`.
- New POs snapshot `Company.address`; PO revisions copy the header snapshot independently. A legacy revision with no header value uses the source Company's address only for the new draft.
- PDF data now separates the Company header, Bill To, and Ship To values. Both the first page and Terms & Conditions header use the Company snapshot.
- Existing Company edit and address management pages remain unchanged. Bill To, Ship To, buyer identity, logo, signature, GST, and financial calculations retain their established sources and behavior.

## Database and historical data
Migration `V41__vendor_po_company_header_address_snapshot.sql` adds `company_header_address` and backfills only DRAFT rows with a nonblank current `companies.address`. It does not alter Bill To/Ship To snapshots or issued PDF bytes. Rows without a reliable Company address remain NULL and render a safe `-` fallback. Existing issued PDFs continue to be served from `issued_pdf`.

## Impacts
- **Entities/database:** one embedded address snapshot and V41 migration.
- **Services/PDF:** PO create/revision snapshots and distinct template data variables.
- **Controllers/API/UI:** no new endpoint or screen; existing Company edit persists `Company.address`.
- **Business rules/security:** tenant Company is obtained through existing service context; CompanyAddress selection and ownership validation remain unchanged.
- **Configuration/dependencies:** none.
- **README:** no update applies; this corrects an existing workflow without changing setup or capabilities.

## Documentation updates
Updated backend architecture and multi-tenant rules, test case matrix, test progress, and this branch record with its testing guide.

## Validation and outcomes
- Focused suite (Vendor PO service, PDF snapshot/integration, Company service, Admin controller): **83 passed**.
- Final VendorPoServiceTest rerun after issued-PDF preservation assertion: **27 passed**.
- PostgreSQL V41 migration validation: **2 passed**.
- All commands used offline Maven and skipped formatting per the focused test configuration.

## Known limitations
Legacy issued POs without a saved header snapshot are not backfilled. Their stored issued PDF remains unchanged; if such a PDF must be newly generated, the missing header is rendered as `-` rather than fabricated. Legacy drafts are backfilled only when a current Company address is available.

## Related commits and PRs
Recorded in Git history for this branch after completion.
