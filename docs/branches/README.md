# Branch Documentation Index

Branch records preserve the objective, implementation decisions, and validation guidance for completed and in-progress development work. Use this index to find prior work without reconstructing it from Git history.

## Naming convention

For branch `<branch-name>`, maintain the paired files:

- `docs/branches/<branch-name>.md` — development record.
- `docs/branches/<branch-name>-TESTING.md` — QA and developer testing guide.

Use the repository's actual branch name, as returned by `git branch --show-current`. Start from [`../templates/BRANCH_DEVELOPMENT_TEMPLATE.md`](../templates/BRANCH_DEVELOPMENT_TEMPLATE.md) and [`../templates/BRANCH_TESTING_TEMPLATE.md`](../templates/BRANCH_TESTING_TEMPLATE.md). See the [Development Documentation Standard](../DEVELOPMENT_DOCUMENTATION_STANDARD.md) and [`../../AGENTS.md`](../../AGENTS.md) for required workflow.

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
