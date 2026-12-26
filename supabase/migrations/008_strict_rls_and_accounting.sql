-- FIROZA / itel (Troyee 2.4) — Phase 3: Live Accounting Tables & Strict RLS Migration
-- Target Supabase Project: ahpcqfelthbusxtevitm
--
-- IMPORTANT PRE-FLIGHT NOTE:
-- Migrations 001 and 002 installed temporary open policies (`USING (true)`) so initial
-- data import and unauthenticated preview could run.
-- BEFORE running Section B (Strict RLS) in production:
--   1. Enable Supabase Auth (Email/Password or Google Sign-In).
--   2. Populate `public.users.auth_uid` with each staff member's `auth.users.id`
--      (or ensure their Supabase Auth email matches `public.users.email`).
--   3. Update the Android client to attach the user's Supabase Auth JWT (`Authorization: Bearer <token>`).
-- Running Section B without authenticated sessions will intentionally deny anonymous reads/writes.

-- ============================================================================
-- SECTION A: Live Double-Entry Voucher, Trade Adjustment & Dual-Role Tables
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.live_vouchers (
    id TEXT PRIMARY KEY,
    voucher_no TEXT NOT NULL UNIQUE,
    voucher_type TEXT NOT NULL CHECK (voucher_type IN ('journal', 'contra', 'receipt', 'payment')),
    voucher_date DATE NOT NULL,
    narration TEXT NOT NULL DEFAULT '',
    total_debit DOUBLE PRECISION NOT NULL CHECK (total_debit >= 0),
    total_credit DOUBLE PRECISION NOT NULL CHECK (total_credit >= 0),
    voided BOOLEAN NOT NULL DEFAULT FALSE,
    created_by TEXT REFERENCES public.users(id),
    created_at BIGINT NOT NULL,
    CONSTRAINT chk_live_voucher_balanced CHECK (ABS(total_debit - total_credit) < 0.01)
);

CREATE TABLE IF NOT EXISTS public.live_voucher_lines (
    id TEXT PRIMARY KEY,
    voucher_id TEXT NOT NULL REFERENCES public.live_vouchers(id) ON DELETE CASCADE,
    line_no INTEGER NOT NULL CHECK (line_no > 0),
    ledger_name TEXT NOT NULL,
    account_group TEXT NOT NULL DEFAULT '',
    debit DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (credit >= 0),
    note TEXT NOT NULL DEFAULT '',
    CONSTRAINT chk_line_single_side CHECK (NOT (debit > 0 AND credit > 0))
);

CREATE INDEX IF NOT EXISTS idx_live_vouchers_date ON public.live_vouchers(voucher_date DESC);
CREATE INDEX IF NOT EXISTS idx_live_voucher_lines_voucher ON public.live_voucher_lines(voucher_id);

CREATE TABLE IF NOT EXISTS public.trade_adjustments (
    id TEXT PRIMARY KEY,
    entry_date DATE NOT NULL,
    party_name TEXT NOT NULL,
    invoice_ref TEXT NOT NULL DEFAULT '',
    role_type TEXT NOT NULL CHECK (role_type IN ('dual_role', 'customer', 'supplier')),
    bonus_qty INTEGER NOT NULL DEFAULT 0 CHECK (bonus_qty >= 0),
    other_less_amount DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (other_less_amount >= 0),
    contra_amount DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (contra_amount >= 0),
    note TEXT NOT NULL DEFAULT '',
    created_by TEXT REFERENCES public.users(id),
    created_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_trade_adjustments_date ON public.trade_adjustments(entry_date DESC);
CREATE INDEX IF NOT EXISTS idx_trade_adjustments_party ON public.trade_adjustments(party_name);

CREATE TABLE IF NOT EXISTS public.dual_role_parties (
    id TEXT PRIMARY KEY,
    party_name TEXT NOT NULL UNIQUE,
    supplier_id TEXT,
    customer_id TEXT,
    sales_count_hint INTEGER NOT NULL DEFAULT 0,
    purchase_count_hint INTEGER NOT NULL DEFAULT 0,
    note TEXT NOT NULL DEFAULT '',
    created_at BIGINT NOT NULL
);

INSERT INTO public.dual_role_parties (id, party_name, sales_count_hint, purchase_count_hint, note, created_at)
VALUES (
    'dual-esamprity-001',
    'E Samprity BD LTD',
    4,
    0,
    'Identified in Troyee 2.4 archive: appears in troyee_suppliers and on 4 troyee_sales_invoices.',
    EXTRACT(EPOCH FROM NOW())::BIGINT * 1000
)
ON CONFLICT (party_name) DO NOTHING;

-- Optional auth_uid mapping column on public.users for strict RLS resolution
ALTER TABLE public.users
    ADD COLUMN IF NOT EXISTS auth_uid UUID UNIQUE;

-- ============================================================================
-- SECTION B: Helper Functions & Strict Role-Based Row Level Security (RLS)
-- ============================================================================

CREATE OR REPLACE FUNCTION public.app_current_user_id()
RETURNS TEXT
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.id
    FROM public.users u
    WHERE u.active = TRUE
      AND (
          u.auth_uid = auth.uid()
          OR (
              u.auth_uid IS NULL
              AND LOWER(u.email) = LOWER(COALESCE(auth.jwt() ->> 'email', ''))
          )
      )
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.app_current_user_role()
RETURNS TEXT
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.role
    FROM public.users u
    WHERE u.id = public.app_current_user_id()
      AND u.active = TRUE
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.app_is_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.app_current_user_role() = 'admin';
$$;

CREATE OR REPLACE FUNCTION public.app_is_manager_or_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.app_current_user_role() IN ('admin', 'manager');
$$;

-- 1) Drop open permissive policies from 001 & 002 and lock down Troyee archive tables
--    (Authenticated staff can read archive; only admins can modify.)
DO $$
DECLARE
    t TEXT;
    troyee_tables TEXT[] := ARRAY[
        'troyee_companies',
        'troyee_account_groups',
        'troyee_ledgers',
        'troyee_customers',
        'troyee_suppliers',
        'troyee_products',
        'troyee_stock_summary',
        'troyee_vouchers',
        'troyee_voucher_lines',
        'troyee_sales_invoices',
        'troyee_sales_invoice_items',
        'troyee_purchase_invoices',
        'troyee_purchase_invoice_items',
        'troyee_receivable_entries',
        'troyee_cash_book_entries',
        'troyee_account_group_summary',
        'troyee_trial_balance',
        'troyee_financial_report_lines'
    ];
BEGIN
    FOREACH t IN ARRAY troyee_tables LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('DROP POLICY IF EXISTS firoza_troyee_all ON public.%I', t);
        EXECUTE format('DROP POLICY IF EXISTS troyee_auth_read ON public.%I', t);
        EXECUTE format('DROP POLICY IF EXISTS troyee_admin_write ON public.%I', t);
        EXECUTE format(
            'CREATE POLICY troyee_auth_read ON public.%I FOR SELECT TO authenticated USING (public.app_current_user_id() IS NOT NULL)',
            t
        );
        EXECUTE format(
            'CREATE POLICY troyee_admin_write ON public.%I FOR ALL TO authenticated USING (public.app_is_admin()) WITH CHECK (public.app_is_admin())',
            t
        );
    END LOOP;
END $$;

-- 2) Lock down Phase 3 live accounting tables
DO $$
DECLARE
    t TEXT;
    acct_tables TEXT[] := ARRAY[
        'live_vouchers',
        'live_voucher_lines',
        'trade_adjustments',
        'dual_role_parties'
    ];
BEGIN
    FOREACH t IN ARRAY acct_tables LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('DROP POLICY IF EXISTS acct_auth_read ON public.%I', t);
        EXECUTE format('DROP POLICY IF EXISTS acct_admin_manage ON public.%I', t);
        EXECUTE format(
            'CREATE POLICY acct_auth_read ON public.%I FOR SELECT TO authenticated USING (public.app_is_manager_or_admin())',
            t
        );
        EXECUTE format(
            'CREATE POLICY acct_admin_manage ON public.%I FOR ALL TO authenticated USING (public.app_is_admin()) WITH CHECK (public.app_is_admin())',
            t
        );
    END LOOP;
END $$;

-- 3) Drop open sync policies on operational tables and apply role-scoped RLS
DO $$
DECLARE
    t TEXT;
    ops_tables TEXT[] := ARRAY[
        'users',
        'products',
        'retailers',
        'retailer_salesman_assignments',
        'retailer_approval_requests',
        'stock_receipts',
        'imei_units',
        'sales',
        'stock_movements',
        'retailer_payments',
        'supplier_payments',
        'deposits',
        'expenses',
        'sales_returns',
        'purchase_returns',
        'dealer_blocks',
        'dealer_risk_assessments',
        'business_audit',
        'business_settings',
        'deleted_records'
    ];
BEGIN
    FOREACH t IN ARRAY ops_tables LOOP
        EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('DROP POLICY IF EXISTS firoza_sync_all ON public.%I', t);
        EXECUTE format('DROP POLICY IF EXISTS firoza_admin_all ON public.%I', t);
        EXECUTE format(
            'CREATE POLICY firoza_admin_all ON public.%I FOR ALL TO authenticated USING (public.app_is_admin()) WITH CHECK (public.app_is_admin())',
            t
        );
    END LOOP;
END $$;

-- Non-admin authenticated users: scoped operational access
DROP POLICY IF EXISTS users_self_read ON public.users;
CREATE POLICY users_self_read ON public.users
    FOR SELECT TO authenticated
    USING (id = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS products_staff_read ON public.products;
CREATE POLICY products_staff_read ON public.products
    FOR SELECT TO authenticated
    USING (public.app_current_user_id() IS NOT NULL);

DROP POLICY IF EXISTS imei_staff_read ON public.imei_units;
CREATE POLICY imei_staff_read ON public.imei_units
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id() OR status = 'in_stock');

DROP POLICY IF EXISTS retailers_staff_read ON public.retailers;
CREATE POLICY retailers_staff_read ON public.retailers
    FOR SELECT TO authenticated
    USING (
        public.app_is_manager_or_admin()
        OR salesman_id = public.app_current_user_id()
        OR EXISTS (
            SELECT 1 FROM public.retailer_salesman_assignments a
            WHERE a.retailer_id = retailers.id
              AND a.salesman_id = public.app_current_user_id()
              AND a.active = TRUE
        )
    );

DROP POLICY IF EXISTS sales_staff_read_insert ON public.sales;
DROP POLICY IF EXISTS sales_staff_read ON public.sales;
DROP POLICY IF EXISTS sales_staff_insert ON public.sales;
CREATE POLICY sales_staff_read ON public.sales
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());
CREATE POLICY sales_staff_insert ON public.sales
    FOR INSERT TO authenticated
    WITH CHECK (salesman_id = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS payments_staff_read ON public.retailer_payments;
DROP POLICY IF EXISTS payments_staff_insert ON public.retailer_payments;
CREATE POLICY payments_staff_read ON public.retailer_payments
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());
CREATE POLICY payments_staff_insert ON public.retailer_payments
    FOR INSERT TO authenticated
    WITH CHECK (salesman_id = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS deposits_staff_read ON public.deposits;
DROP POLICY IF EXISTS deposits_staff_insert ON public.deposits;
CREATE POLICY deposits_staff_read ON public.deposits
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());
CREATE POLICY deposits_staff_insert ON public.deposits
    FOR INSERT TO authenticated
    WITH CHECK (salesman_id = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS expenses_staff_read ON public.expenses;
CREATE POLICY expenses_staff_read ON public.expenses
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());

DROP POLICY IF EXISTS settings_staff_read ON public.business_settings;
CREATE POLICY settings_staff_read ON public.business_settings
    FOR SELECT TO authenticated
    USING (public.app_current_user_id() IS NOT NULL);

DROP POLICY IF EXISTS assignments_staff_read ON public.retailer_salesman_assignments;
CREATE POLICY assignments_staff_read ON public.retailer_salesman_assignments
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());

DROP POLICY IF EXISTS approvals_staff_read ON public.retailer_approval_requests;
DROP POLICY IF EXISTS approvals_staff_insert ON public.retailer_approval_requests;
CREATE POLICY approvals_staff_read ON public.retailer_approval_requests
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR requested_by = public.app_current_user_id());
CREATE POLICY approvals_staff_insert ON public.retailer_approval_requests
    FOR INSERT TO authenticated
    WITH CHECK (requested_by = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS stock_receipts_manager_read ON public.stock_receipts;
CREATE POLICY stock_receipts_manager_read ON public.stock_receipts
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin());

DROP POLICY IF EXISTS stock_movements_staff_read ON public.stock_movements;
CREATE POLICY stock_movements_staff_read ON public.stock_movements
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());

DROP POLICY IF EXISTS sales_returns_staff_read ON public.sales_returns;
DROP POLICY IF EXISTS sales_returns_staff_insert ON public.sales_returns;
CREATE POLICY sales_returns_staff_read ON public.sales_returns
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin() OR salesman_id = public.app_current_user_id());
CREATE POLICY sales_returns_staff_insert ON public.sales_returns
    FOR INSERT TO authenticated
    WITH CHECK (salesman_id = public.app_current_user_id() OR public.app_is_manager_or_admin());

DROP POLICY IF EXISTS purchase_returns_manager_read ON public.purchase_returns;
CREATE POLICY purchase_returns_manager_read ON public.purchase_returns
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin());

DROP POLICY IF EXISTS supplier_payments_manager_read ON public.supplier_payments;
CREATE POLICY supplier_payments_manager_read ON public.supplier_payments
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin());

DROP POLICY IF EXISTS dealer_blocks_staff_read ON public.dealer_blocks;
CREATE POLICY dealer_blocks_staff_read ON public.dealer_blocks
    FOR SELECT TO authenticated
    USING (public.app_current_user_id() IS NOT NULL);

DROP POLICY IF EXISTS dealer_risk_manager_read ON public.dealer_risk_assessments;
CREATE POLICY dealer_risk_manager_read ON public.dealer_risk_assessments
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin());

DROP POLICY IF EXISTS audit_manager_read ON public.business_audit;
CREATE POLICY audit_manager_read ON public.business_audit
    FOR SELECT TO authenticated
    USING (public.app_is_manager_or_admin());

DROP POLICY IF EXISTS deleted_records_staff_read ON public.deleted_records;
CREATE POLICY deleted_records_staff_read ON public.deleted_records
    FOR SELECT TO authenticated
    USING (public.app_current_user_id() IS NOT NULL);
