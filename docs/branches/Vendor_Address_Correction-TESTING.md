# Branch Testing Guide: Vendor_Address_Correction

## Objective
Verify Company Header Address remains independent from Vendor PO Bill To and Ship To, renders correctly on both PDF pages, and migration preserves historical records.

## Preconditions
- Run from the repository root with the E2E Maven settings and required dependencies cached.
- For PostgreSQL migration validation, use a disposable database and set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; the test creates and drops an isolated schema.
- Company page behavior uses the existing tenant admin workflow; no new UI is introduced.

## Focused automated validation
```powershell
mvn -o -s target/maven-settings-e2e.xml '-Dformatter.skip=true' '-Dtest=VendorPoServiceTest,VendorPdfServiceSnapshotTest,VendorPdfServiceIntegrationTest,CompanyServiceTest,AdminControllerTest' test
```
Expected: Company.address persistence, independent PO snapshots, revisions, and PDF outputs pass.

```powershell
mvn -o -s target/maven-settings-e2e.xml '-Dformatter.skip=true' '-DvendorPoMigrationTest=true' '-Dtest=VendorPoMigrationPostgresTest' test
```
Expected: V41 creates the column, backfills eligible drafts, leaves issued rows and saved PDF bytes intact, and preserves Bill To/Ship To.

## Scenarios and expected results
1. **New PO:** use distinct Company.address, Bill To, and Ship To values. Each saved snapshot equals its own source.
2. **Change Bill To:** only Bill To snapshot changes; header and Ship To remain the same.
3. **Change Ship To:** only Ship To snapshot changes; header and Bill To remain the same.
4. **Edit Company profile:** save a new Company.address through the existing edit page. It persists without modifying either location snapshot on an existing PO.
5. **Revision:** new draft retains distinct snapshots; source PO and saved issued PDF bytes are unchanged. Legacy source without header snapshot uses current Company.address only for the new revision.
6. **PDF:** Company header address appears on the first and Terms pages; Bill To and Ship To render their respective snapshots. GST and financial output remain unchanged.
7. **Migration:** only DRAFT records with nonblank Company.address receive a backfill. Issued rows and issued_pdf bytes remain unchanged; drafts without reliable address stay NULL.
8. **Tenant isolation:** existing authenticated Company scoping and cross-Company CompanyAddress rejection remain in force.

## Execution record (2026-12-16)
| Validation | Result | Evidence |
|---|---|---|
| Focused Company, PO service, PDF, and Admin controller suite | Pass | 83 tests, 0 failures/errors/skips |
| PO service final rerun | Pass | 27 tests, 0 failures/errors/skips |
| PostgreSQL V41 migration validation | Pass | 2 tests, 0 failures/errors/skips |
| PDF output | Pass | Integration assertions cover first page, Terms page, Bill To, and Ship To |

The PDF run logged a nonfatal PDFBox cache write warning; it did not affect test results.
