-- =============================================================================
-- ITEL (Troyee Enterprise Version - 2.4) -> Supabase Archive Schema
-- Target Project: ahpcqfelthbusxtevitm
-- Run order: 1) 001_firoza_360_schema.sql
--            2) 002_itel_troyee_archive_schema.sql  (this file)
--            3) 003_itel_firoza_app_import.sql      (live app tables, no double-counting)
--            4) 004_itel_troyee_data_part1_masters.sql
--            5) 005_itel_troyee_data_part2_invoices.sql
--            6) 006_itel_troyee_data_part3_vouchers.sql
--            7) 007_itel_troyee_data_part4_receivables_cash.sql
-- Safe to re-run (idempotent).
-- =============================================================================

CREATE TABLE IF NOT EXISTS public.troyee_companies (
    id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    address TEXT,
    address_line_2 TEXT,
    currency TEXT NOT NULL DEFAULT 'BDT',
    source_system TEXT,
    note TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_account_groups (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_ledgers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    ledger_type TEXT,
    account_group TEXT,
    parent_ledger_name TEXT,
    period_from DATE,
    period_to DATE,
    opening_debit NUMERIC(18,2),
    opening_credit NUMERIC(18,2),
    transaction_debit NUMERIC(18,2),
    transaction_credit NUMERIC(18,2),
    closing_debit NUMERIC(18,2),
    closing_credit NUMERIC(18,2),
    is_aggregate BOOLEAN NOT NULL DEFAULT FALSE,
    source_files JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE TABLE IF NOT EXISTS public.troyee_customers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    source_serial INTEGER,
    name TEXT NOT NULL,
    account_group TEXT,
    added_on DATE,
    address TEXT,
    phone TEXT,
    mobile TEXT,
    email TEXT,
    contact_person TEXT,
    comments TEXT,
    balance_period_from DATE,
    balance_period_to DATE,
    opening_balance NUMERIC(18,2),
    transaction_debit NUMERIC(18,2),
    transaction_credit NUMERIC(18,2),
    closing_debit NUMERIC(18,2),
    closing_credit NUMERIC(18,2),
    closing_balance_signed NUMERIC(18,2),
    balance_type TEXT,
    closing_file_debit NUMERIC(18,2),
    closing_file_credit NUMERIC(18,2),
    source_files JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE TABLE IF NOT EXISTS public.troyee_suppliers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    source_serial INTEGER,
    name TEXT NOT NULL,
    account_group TEXT,
    address TEXT,
    phone TEXT,
    mobile TEXT,
    email TEXT,
    closing_debit NUMERIC(18,2),
    closing_credit NUMERIC(18,2),
    balance_note TEXT,
    source_files JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE TABLE IF NOT EXISTS public.troyee_products (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT,
    product_group TEXT,
    unit TEXT,
    opening_qty INTEGER NOT NULL DEFAULT 0,
    opening_rate NUMERIC(18,6),
    opening_value NUMERIC(18,2),
    minimum_level INTEGER NOT NULL DEFAULT 0,
    reorder_level INTEGER NOT NULL DEFAULT 0,
    closing_qty INTEGER NOT NULL DEFAULT 0,
    closing_rate NUMERIC(18,6),
    closing_value NUMERIC(18,2),
    source_files JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE TABLE IF NOT EXISTS public.troyee_stock_summary (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    product_id UUID NOT NULL,
    product_name TEXT NOT NULL,
    product_group TEXT,
    unit TEXT,
    period_from DATE,
    period_to DATE,
    opening_qty INTEGER NOT NULL DEFAULT 0,
    opening_rate NUMERIC(18,6),
    opening_value NUMERIC(18,2),
    inward_qty INTEGER NOT NULL DEFAULT 0,
    inward_rate NUMERIC(18,6),
    inward_value NUMERIC(18,2),
    outward_qty INTEGER NOT NULL DEFAULT 0,
    outward_rate NUMERIC(18,6),
    outward_value NUMERIC(18,2),
    closing_qty INTEGER NOT NULL DEFAULT 0,
    closing_rate NUMERIC(18,6),
    closing_value NUMERIC(18,2),
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_vouchers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    voucher_no TEXT NOT NULL,
    voucher_type TEXT NOT NULL,
    report_section TEXT,
    voucher_date DATE,
    narration TEXT,
    total_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_voucher_lines (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    voucher_id UUID NOT NULL,
    voucher_no TEXT NOT NULL,
    voucher_date DATE,
    line_no INTEGER NOT NULL,
    ledger_id UUID,
    ledger_name TEXT NOT NULL,
    debit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    credit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_sales_invoices (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    invoice_no TEXT NOT NULL,
    invoice_date DATE,
    party_name TEXT NOT NULL,
    customer_id UUID,
    supplier_id UUID,
    voucher_id UUID,
    total_qty INTEGER NOT NULL DEFAULT 0,
    bonus_qty INTEGER NOT NULL DEFAULT 0,
    gross_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    other_less_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    vat_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    total_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_sales_invoice_items (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    invoice_id UUID NOT NULL,
    invoice_no TEXT NOT NULL,
    invoice_date DATE,
    party_name TEXT,
    product_id UUID,
    product_name TEXT NOT NULL,
    qty INTEGER NOT NULL DEFAULT 0,
    unit TEXT,
    bonus_qty INTEGER NOT NULL DEFAULT 0,
    rate NUMERIC(18,6) NOT NULL DEFAULT 0.0,
    per_unit TEXT,
    other_less_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    vat_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    line_total NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_purchase_invoices (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    invoice_no TEXT NOT NULL,
    invoice_date DATE,
    party_name TEXT NOT NULL,
    customer_id UUID,
    supplier_id UUID,
    voucher_id UUID,
    total_qty INTEGER NOT NULL DEFAULT 0,
    bonus_qty INTEGER NOT NULL DEFAULT 0,
    gross_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    other_less_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    vat_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    total_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_purchase_invoice_items (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    invoice_id UUID NOT NULL,
    invoice_no TEXT NOT NULL,
    invoice_date DATE,
    party_name TEXT,
    product_id UUID,
    product_name TEXT NOT NULL,
    qty INTEGER NOT NULL DEFAULT 0,
    unit TEXT,
    bonus_qty INTEGER NOT NULL DEFAULT 0,
    rate NUMERIC(18,6) NOT NULL DEFAULT 0.0,
    per_unit TEXT,
    other_less_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    vat_amount NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    line_total NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_receivable_entries (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    customer_id UUID,
    party_name TEXT NOT NULL,
    voucher_no TEXT,
    bill_no TEXT,
    bill_date DATE,
    due_date DATE,
    receipt_date DATE,
    receipt_date_was_sentinel BOOLEAN NOT NULL DEFAULT FALSE,
    debit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    credit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    balance_amount NUMERIC(18,2),
    balance_type TEXT,
    overdue_days INTEGER,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_cash_book_entries (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    account_name TEXT NOT NULL,
    entry_date DATE,
    particular_name TEXT,
    ledger_id UUID,
    voucher_type TEXT,
    voucher_no TEXT,
    voucher_id UUID,
    debit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    credit NUMERIC(18,2) NOT NULL DEFAULT 0.0,
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_account_group_summary (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    account_group TEXT NOT NULL,
    ledger_name TEXT NOT NULL,
    period_from DATE,
    period_to DATE,
    summary_type TEXT,
    opening_balance NUMERIC(18,2),
    transaction_debit NUMERIC(18,2),
    transaction_credit NUMERIC(18,2),
    closing_debit NUMERIC(18,2),
    closing_credit NUMERIC(18,2),
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_trial_balance (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    account_group TEXT NOT NULL,
    ledger_name TEXT NOT NULL,
    period_from DATE,
    period_to DATE,
    opening_debit NUMERIC(18,2),
    opening_credit NUMERIC(18,2),
    opening_balance_type TEXT,
    transaction_debit NUMERIC(18,2),
    transaction_credit NUMERIC(18,2),
    closing_debit NUMERIC(18,2),
    closing_credit NUMERIC(18,2),
    source_file TEXT
);

CREATE TABLE IF NOT EXISTS public.troyee_financial_report_lines (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES public.troyee_companies(id) ON DELETE CASCADE,
    report_name TEXT NOT NULL,
    section TEXT,
    side TEXT,
    line_name TEXT NOT NULL,
    amount NUMERIC(18,2),
    is_total BOOLEAN NOT NULL DEFAULT FALSE,
    amount_source TEXT,
    period_from DATE,
    period_to DATE,
    sort_order INTEGER NOT NULL DEFAULT 0,
    source_file TEXT
);

-- Performance Indexes
CREATE INDEX IF NOT EXISTS idx_troyee_vouchers_date_type ON public.troyee_vouchers (voucher_date, voucher_type);
CREATE INDEX IF NOT EXISTS idx_troyee_voucher_lines_voucher_id ON public.troyee_voucher_lines (voucher_id);
CREATE INDEX IF NOT EXISTS idx_troyee_voucher_lines_ledger_id ON public.troyee_voucher_lines (ledger_id);
CREATE INDEX IF NOT EXISTS idx_troyee_sales_invoices_date_cust ON public.troyee_sales_invoices (invoice_date, customer_id);
CREATE INDEX IF NOT EXISTS idx_troyee_sales_items_inv_id ON public.troyee_sales_invoice_items (invoice_id);
CREATE INDEX IF NOT EXISTS idx_troyee_sales_items_prod_id ON public.troyee_sales_invoice_items (product_id);
CREATE INDEX IF NOT EXISTS idx_troyee_purchase_invoices_date_sup ON public.troyee_purchase_invoices (invoice_date, supplier_id);
CREATE INDEX IF NOT EXISTS idx_troyee_purchase_items_inv_id ON public.troyee_purchase_invoice_items (invoice_id);
CREATE INDEX IF NOT EXISTS idx_troyee_receivable_cust_date ON public.troyee_receivable_entries (customer_id, bill_date);
CREATE INDEX IF NOT EXISTS idx_troyee_cash_book_date ON public.troyee_cash_book_entries (entry_date);

-- Reconciliation View
CREATE OR REPLACE VIEW public.v_troyee_reconciliation AS
SELECT 'troyee_products' AS metric, COUNT(*)::numeric AS count_val, ROUND(COALESCE(SUM(closing_value), 0), 2) AS amount_val FROM public.troyee_products
UNION ALL
SELECT 'troyee_customers_net_due', COUNT(*)::numeric, ROUND(COALESCE(SUM(COALESCE(closing_debit,0) - COALESCE(closing_credit,0)), 0), 2) FROM public.troyee_customers
UNION ALL
SELECT 'troyee_sales_invoices', COUNT(*)::numeric, ROUND(COALESCE(SUM(total_amount), 0), 2) FROM public.troyee_sales_invoices
UNION ALL
SELECT 'troyee_purchase_invoices', COUNT(*)::numeric, ROUND(COALESCE(SUM(total_amount), 0), 2) FROM public.troyee_purchase_invoices
UNION ALL
SELECT 'troyee_voucher_lines_debit', COUNT(*)::numeric, ROUND(COALESCE(SUM(debit), 0), 2) FROM public.troyee_voucher_lines
UNION ALL
SELECT 'troyee_voucher_lines_credit', COUNT(*)::numeric, ROUND(COALESCE(SUM(credit), 0), 2) FROM public.troyee_voucher_lines
UNION ALL
SELECT 'troyee_cash_book_net', COUNT(*)::numeric, ROUND(COALESCE(SUM(debit - credit), 0), 2) FROM public.troyee_cash_book_entries
UNION ALL
SELECT 'troyee_receivables_net', COUNT(*)::numeric, ROUND(COALESCE(SUM(debit - credit), 0), 2) FROM public.troyee_receivable_entries;

-- Enable RLS matching Firoza 360 policy model
DO $$
DECLARE
    t TEXT;
    tables TEXT[] := ARRAY[
        'troyee_companies', 'troyee_account_groups', 'troyee_ledgers',
        'troyee_customers', 'troyee_suppliers', 'troyee_products',
        'troyee_stock_summary', 'troyee_vouchers', 'troyee_voucher_lines',
        'troyee_sales_invoices', 'troyee_sales_invoice_items',
        'troyee_purchase_invoices', 'troyee_purchase_invoice_items',
        'troyee_receivable_entries', 'troyee_cash_book_entries',
        'troyee_account_group_summary', 'troyee_trial_balance',
        'troyee_financial_report_lines'
    ];
BEGIN
    FOREACH t IN ARRAY tables LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('DROP POLICY IF EXISTS firoza_troyee_all ON public.%I', t);
        EXECUTE format('CREATE POLICY firoza_troyee_all ON public.%I FOR ALL USING (true) WITH CHECK (true)', t);
    END LOOP;
END $$;
