ALTER TABLE vendor_purchase_order
    ADD COLUMN company_header_address TEXT;

-- Drafts can safely use the currently maintained Company address; issued snapshots are immutable.
UPDATE vendor_purchase_order po
SET company_header_address = c.address
FROM companies c
WHERE c.id = po.company_id
  AND po.status = 'DRAFT'
  AND c.address IS NOT NULL
  AND BTRIM(c.address) <> '';

COMMENT ON COLUMN vendor_purchase_order.company_header_address IS
    'Independent snapshot of the Company free-text address shown in the PO header';
