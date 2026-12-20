# Branch Documentation Index

Branch records preserve the objective, implementation decisions, and validation guidance for completed and in-progress development work. Use this index to find prior work without reconstructing it from Git history.

## Naming convention

For new work, use a sequential, date-prefixed pair: `<NN>-<YYYY-MM-DD>-<topic>.md` and `<NN>-<YYYY-MM-DD>-<topic>-TESTING.md`. Increment `NN` for each work record started on the same date. This prefix identifies documentation chronology, not the Git branch; record the Git branch name inside each document.

For each work item, maintain the paired files described above:

- `docs/branches/<NN>-<YYYY-MM-DD>-<topic>.md` — development record.
- `docs/branches/<NN>-<YYYY-MM-DD>-<topic>-TESTING.md` — QA and developer testing guide.

Start from [`../templates/BRANCH_DEVELOPMENT_TEMPLATE.md`](../templates/BRANCH_DEVELOPMENT_TEMPLATE.md) and [`../templates/BRANCH_TESTING_TEMPLATE.md`](../templates/BRANCH_TESTING_TEMPLATE.md). See the [Development Documentation Standard](../DEVELOPMENT_DOCUMENTATION_STANDARD.md) and [`../../AGENTS.md`](../../AGENTS.md) for required workflow.

## Branch records

| Branch / work | Development document | Testing guide |
|---|---|---|
| Vendor PO number sequence | [vendor_po_number.md](vendor_po_number.md) | [vendor_po_number-TESTING.md](vendor_po_number-TESTING.md) |
| Company GSTN fix summary | [COMPANY_GSTN_FIX_SUMMARY.md](COMPANY_GSTN_FIX_SUMMARY.md) | Not present |
| Vendor upload via Excel | [Vendor_Upload_via_Excel.md](Vendor_Upload_via_Excel.md) | Not present |
| Vendor PO | [Vendor-PO.md](Vendor-PO.md) | Not present |
| Vendor PO terms and conditions | [Vendor-PO-TnC.md](Vendor-PO-TnC.md) | Not present |
| Vendor PO redesign — Phases 0.1–8, address corrections, and paginated list presentation fix | [vendor-po-redesign.md](vendor-po-redesign.md) | [vendor-po-redesign-TESTING.md](vendor-po-redesign-TESTING.md) |
| Vendor PO PDF formatting, dynamic columns, overflow, and unit persistence | [vendor-po-pdf-financial-formatting.md](vendor-po-pdf-financial-formatting.md) | [vendor-po-redesign-TESTING.md](vendor-po-redesign-TESTING.md) |
| Development documentation standard (`documentation`) | [documentation.md](documentation.md) | [documentation-TESTING.md](documentation-TESTING.md) |
| Database optimization and order price binding (db_optimize) | [db_optimize.md](db_optimize.md), [Order_Manager_DB_Optimization_Playbook.md](Order_Manager_DB_Optimization_Playbook.md) | [db_optimize-TESTING.md](db_optimize-TESTING.md) |
| Checked-out database optimization work (`db_optimize_3.1`) | [db_optimize_3.1.md](db_optimize_3.1.md) | [db_optimize_3.1-TESTING.md](db_optimize_3.1-TESTING.md) |
| Playwright Java E2E foundation and core read-only coverage — Phases 1 and 2 | [playwright_e2e.md](playwright_e2e.md) | [playwright_e2e-TESTING.md](playwright_e2e-TESTING.md) |
| Dashboard and Orders filtering, creation ordering, and state persistence | [dashboard-orders-filtering.md](dashboard-orders-filtering.md) | [dashboard-orders-filtering-TESTING.md](dashboard-orders-filtering-TESTING.md) |

“Not present” identifies an absent historical testing guide; no historical records are fabricated. Add rows when branch documents are created, and keep links paired for new work.

| Orders rendering with OSIV disabled | [OrdersRendering.md](OrdersRendering.md) | [OrdersRendering-TESTING.md](OrdersRendering-TESTING.md) |
| Orders list service contract compile fix (main) | [main.md](main.md) | [main-TESTING.md](main-TESTING.md) |
| Vendor PO Company header address correction | [Vendor_Address_Correction.md](Vendor_Address_Correction.md) | [Vendor_Address_Correction-TESTING.md](Vendor_Address_Correction-TESTING.md) |
| Active-user session keep-alive (`session-expires`) | [01-2026-12-19-session-expiry.md](01-2026-12-19-session-expiry.md) | [01-2026-12-19-session-expiry-TESTING.md](01-2026-12-19-session-expiry-TESTING.md) |
| Global exception JSON timestamp serialization reliability | [02-2026-12-20-global-exception-serialization.md](02-2026-12-20-global-exception-serialization.md) | [02-2026-12-20-global-exception-serialization-TESTING.md](02-2026-12-20-global-exception-serialization-TESTING.md) |
| Hibernate Orders pagination audit | [03-2026-12-20-hibernate-pagination-audit.md](03-2026-12-20-hibernate-pagination-audit.md) | [03-2026-12-20-hibernate-pagination-audit-TESTING.md](03-2026-12-20-hibernate-pagination-audit-TESTING.md) |
