-- FIROZA / itel — Unified Real Customer & Supplier Ledger Views
-- Target Supabase Project: ahpcqfelthbusxtevitm
-- Purpose: Treat all historical sales/purchase invoices, receivables, cash book
--          and live post-migration operational records as ONE unified ledger
--          with ZERO double-counting of opening checkpoint rows (tr-open-*).
-- Safe to re-run (idempotent). All UUID IDs cast to TEXT & NUMERIC to DOUBLE PRECISION.

-- ============================================================================
-- 1. Unified Customer Transaction History (Chronological)
-- ============================================================================
CREATE OR REPLACE VIEW public.v_customer_transactions AS
-- Historical sales invoices
SELECT
    ('inv:' || i.id::TEXT) AS entry_id,
    i.customer_id::TEXT AS customer_id,
    i.party_name::TEXT AS party_name,
    i.invoice_date::DATE AS tx_date,
    'sales_invoice'::TEXT AS tx_type,
    COALESCE(i.invoice_no, '')::TEXT AS ref_no,
    CONCAT('Sales Invoice #', COALESCE(i.invoice_no, ''), ' (', COALESCE(i.total_qty, 0), ' pcs)')::TEXT AS description,
    COALESCE(i.total_amount, 0.0)::DOUBLE PRECISION AS debit,
    0.0::DOUBLE PRECISION AS credit,
    'historical'::TEXT AS source_layer
FROM public.troyee_sales_invoices i
WHERE i.customer_id IS NOT NULL

UNION ALL

-- Historical cash / bank receipts & payments matching a customer
-- (In Troyee cash book, customer receipt is in debit [Cash Dr / Party Cr] and payment is in credit.)
SELECT
    ('cb:' || c.id::TEXT) AS entry_id,
    cust.id::TEXT AS customer_id,
    COALESCE(cust.name, c.particular_name)::TEXT AS party_name,
    c.entry_date::DATE AS tx_date,
    COALESCE(NULLIF(LOWER(c.voucher_type), ''), 'cash_book')::TEXT AS tx_type,
    COALESCE(c.voucher_no, '')::TEXT AS ref_no,
    CONCAT(COALESCE(c.voucher_type, 'Cash Book'), ' • ', COALESCE(c.account_name, ''))::TEXT AS description,
    COALESCE(c.credit, 0.0)::DOUBLE PRECISION AS debit,
    COALESCE(c.debit, 0.0)::DOUBLE PRECISION AS credit,
    'historical'::TEXT AS source_layer
FROM public.troyee_cash_book_entries c
JOIN public.troyee_customers cust
  ON LOWER(TRIM(cust.name)) = LOWER(TRIM(c.particular_name))

UNION ALL

-- Live post-migration operational sales (excludes tr-open-dr-* checkpoints)
SELECT
    ('live_sale:' || s.id::TEXT) AS entry_id,
    s.retailer_id::TEXT AS customer_id,
    r.name::TEXT AS party_name,
    TO_TIMESTAMP(s.created_at / 1000.0)::DATE AS tx_date,
    'live_sale'::TEXT AS tx_type,
    RIGHT(s.id::TEXT, 8)::TEXT AS ref_no,
    'Live Sale Invoice'::TEXT AS description,
    COALESCE(s.total, 0.0)::DOUBLE PRECISION AS debit,
    0.0::DOUBLE PRECISION AS credit,
    'live'::TEXT AS source_layer
FROM public.sales s
JOIN public.retailers r ON r.id::TEXT = s.retailer_id::TEXT
WHERE s.id::TEXT NOT LIKE 'tr-open-dr-%'

UNION ALL

-- Live upfront payments collected on post-migration sales
SELECT
    ('live_sale_paid:' || s.id::TEXT) AS entry_id,
    s.retailer_id::TEXT AS customer_id,
    r.name::TEXT AS party_name,
    TO_TIMESTAMP(s.created_at / 1000.0)::DATE AS tx_date,
    'live_sale_payment'::TEXT AS tx_type,
    RIGHT(s.id::TEXT, 8)::TEXT AS ref_no,
    'Payment on Live Sale'::TEXT AS description,
    0.0::DOUBLE PRECISION AS debit,
    COALESCE(s.paid, 0.0)::DOUBLE PRECISION AS credit,
    'live'::TEXT AS source_layer
FROM public.sales s
JOIN public.retailers r ON r.id::TEXT = s.retailer_id::TEXT
WHERE s.id::TEXT NOT LIKE 'tr-open-dr-%'
  AND COALESCE(s.paid, 0.0) > 0.0

UNION ALL

-- Live post-migration retailer payments (excludes tr-open-cr-* checkpoints)
SELECT
    ('live_pay:' || p.id::TEXT) AS entry_id,
    p.retailer_id::TEXT AS customer_id,
    r.name::TEXT AS party_name,
    TO_TIMESTAMP(p.created_at / 1000.0)::DATE AS tx_date,
    'live_payment'::TEXT AS tx_type,
    RIGHT(p.id::TEXT, 8)::TEXT AS ref_no,
    COALESCE(NULLIF(p.note, ''), 'Customer Payment')::TEXT AS description,
    0.0::DOUBLE PRECISION AS debit,
    COALESCE(p.amount, 0.0)::DOUBLE PRECISION AS credit,
    'live'::TEXT AS source_layer
FROM public.retailer_payments p
JOIN public.retailers r ON r.id::TEXT = p.retailer_id::TEXT
WHERE p.id::TEXT NOT LIKE 'tr-open-cr-%';

-- ============================================================================
-- 2. Reconciled Customer Account Balances (Historical Closing + Live Delta)
-- ============================================================================
CREATE OR REPLACE VIEW public.v_customer_account_balances AS
WITH live_sales AS (
    SELECT
        retailer_id::TEXT AS retailer_id,
        COALESCE(SUM(total), 0.0)::DOUBLE PRECISION AS total_sales,
        COALESCE(SUM(paid), 0.0)::DOUBLE PRECISION AS total_paid
    FROM public.sales
    WHERE id::TEXT NOT LIKE 'tr-open-dr-%'
    GROUP BY retailer_id::TEXT
),
live_payments AS (
    SELECT
        retailer_id::TEXT AS retailer_id,
        COALESCE(SUM(amount), 0.0)::DOUBLE PRECISION AS total_payments
    FROM public.retailer_payments
    WHERE id::TEXT NOT LIKE 'tr-open-cr-%'
    GROUP BY retailer_id::TEXT
)
SELECT
    r.id::TEXT AS customer_id,
    r.name::TEXT AS customer_name,
    r.phone::TEXT AS phone,
    r.address::TEXT AS address,
    r.salesman_id::TEXT AS salesman_id,
    COALESCE(c.opening_balance, 0.0)::DOUBLE PRECISION AS opening_balance,
    COALESCE(c.transaction_debit, 0.0)::DOUBLE PRECISION AS hist_debit,
    COALESCE(c.transaction_credit, 0.0)::DOUBLE PRECISION AS hist_credit,
    (COALESCE(c.closing_debit, 0.0) - COALESCE(c.closing_credit, 0.0))::DOUBLE PRECISION AS hist_closing_net_dr,
    COALESCE(ls.total_sales, 0.0)::DOUBLE PRECISION AS live_sales_debit,
    (COALESCE(ls.total_paid, 0.0) + COALESCE(lp.total_payments, 0.0))::DOUBLE PRECISION AS live_payments_credit,
    (
        (COALESCE(c.closing_debit, 0.0) - COALESCE(c.closing_credit, 0.0))::DOUBLE PRECISION
        + COALESCE(ls.total_sales, 0.0)::DOUBLE PRECISION
        - (COALESCE(ls.total_paid, 0.0) + COALESCE(lp.total_payments, 0.0))::DOUBLE PRECISION
    ) AS current_net_balance_dr
FROM public.retailers r
LEFT JOIN public.troyee_customers c ON c.id::TEXT = r.id::TEXT
LEFT JOIN live_sales ls ON ls.retailer_id = r.id::TEXT
LEFT JOIN live_payments lp ON lp.retailer_id = r.id::TEXT;

-- ============================================================================
-- 3. Unified Supplier Transaction History (Historical + Live Delta)
-- ============================================================================
CREATE OR REPLACE VIEW public.v_supplier_transactions AS
SELECT
    ('pinv:' || p.id::TEXT) AS entry_id,
    p.supplier_id::TEXT AS supplier_id,
    p.party_name::TEXT AS supplier_name,
    p.invoice_date::DATE AS tx_date,
    'purchase_invoice'::TEXT AS tx_type,
    COALESCE(p.invoice_no, '')::TEXT AS ref_no,
    CONCAT('Purchase Invoice #', COALESCE(p.invoice_no, ''), ' (', COALESCE(p.total_qty, 0), ' pcs)')::TEXT AS description,
    0.0::DOUBLE PRECISION AS debit,
    COALESCE(p.total_amount, 0.0)::DOUBLE PRECISION AS credit,
    'historical'::TEXT AS source_layer
FROM public.troyee_purchase_invoices p

UNION ALL

SELECT
    ('live_rcpt:' || sr.id::TEXT) AS entry_id,
    sup.id::TEXT AS supplier_id,
    sr.supplier::TEXT AS supplier_name,
    NULLIF(sr.received_on, '')::DATE AS tx_date,
    'live_stock_receipt'::TEXT AS tx_type,
    COALESCE(sr.purchase_reference, RIGHT(sr.id::TEXT, 8))::TEXT AS ref_no,
    COALESCE(NULLIF(sr.note, ''), 'Live Stock Receipt')::TEXT AS description,
    0.0::DOUBLE PRECISION AS debit,
    (COALESCE(sr.quantity_received, 0) * COALESCE(sr.unit_cost, 0.0))::DOUBLE PRECISION AS credit,
    'live'::TEXT AS source_layer
FROM public.stock_receipts sr
LEFT JOIN public.troyee_suppliers sup
  ON LOWER(TRIM(sup.name)) = LOWER(TRIM(sr.supplier))
WHERE COALESCE(sr.batch_reference, '') <> 'TROYEE_CLOSING_2026_12'

UNION ALL

SELECT
    ('live_spay:' || sp.id::TEXT) AS entry_id,
    sup.id::TEXT AS supplier_id,
    sp.supplier::TEXT AS supplier_name,
    TO_TIMESTAMP(sp.created_at / 1000.0)::DATE AS tx_date,
    'live_supplier_payment'::TEXT AS tx_type,
    RIGHT(sp.id::TEXT, 8)::TEXT AS ref_no,
    COALESCE(NULLIF(sp.note, ''), 'Supplier Payment')::TEXT AS description,
    COALESCE(sp.amount, 0.0)::DOUBLE PRECISION AS debit,
    0.0::DOUBLE PRECISION AS credit,
    'live'::TEXT AS source_layer
FROM public.supplier_payments sp
LEFT JOIN public.troyee_suppliers sup
  ON LOWER(TRIM(sup.name)) = LOWER(TRIM(sp.supplier));

-- Ensure authenticated role can query views (underlying table RLS still applies via security_invoker)
ALTER VIEW public.v_customer_transactions SET (security_invoker = true);
ALTER VIEW public.v_customer_account_balances SET (security_invoker = true);
ALTER VIEW public.v_supplier_transactions SET (security_invoker = true);
