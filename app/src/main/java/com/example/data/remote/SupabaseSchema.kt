package com.example.data.remote

data class SyncTableSpec(
    val name: String,
    val primaryKey: String = "id",
    val conflictColumns: String = primaryKey
)

object SupabaseSchema {
    /**
     * All 18 business tables in dependency-safe push order.
     */
    val BUSINESS_TABLES: List<SyncTableSpec> = listOf(
        SyncTableSpec("users", primaryKey = "id"),
        SyncTableSpec("products", primaryKey = "id"),
        SyncTableSpec("retailers", primaryKey = "id"),
        SyncTableSpec("retailer_salesman_assignments", primaryKey = "id"),
        SyncTableSpec("retailer_approval_requests", primaryKey = "id"),
        SyncTableSpec("stock_receipts", primaryKey = "id"),
        SyncTableSpec("imei_units", primaryKey = "id"),
        SyncTableSpec("sales", primaryKey = "id"),
        SyncTableSpec("stock_movements", primaryKey = "id"),
        SyncTableSpec("retailer_payments", primaryKey = "id"),
        SyncTableSpec("supplier_payments", primaryKey = "id"),
        SyncTableSpec("deposits", primaryKey = "id"),
        SyncTableSpec("expenses", primaryKey = "id"),
        SyncTableSpec("sales_returns", primaryKey = "id"),
        SyncTableSpec("purchase_returns", primaryKey = "id"),
        SyncTableSpec("dealer_blocks", primaryKey = "retailer_id"),
        SyncTableSpec("dealer_risk_assessments", primaryKey = "retailer_id"),
        SyncTableSpec("business_audit", primaryKey = "id")
    )

    const val TABLE_SETTINGS = "business_settings"
    const val TABLE_DELETED_RECORDS = "deleted_records"

    // Markers used by the reconciled Troyee Enterprise 2.4 migration (003_itel_firoza_app_import.sql)
    const val TROYEE_OPENING_SALE_PREFIX = "tr-open-dr-"
    const val TROYEE_OPENING_CREDIT_PREFIX = "tr-open-cr-"
    const val TROYEE_CLOSING_STOCK_BATCH = "TROYEE_CLOSING_2026_12"
    const val TROYEE_FALLBACK_OWNER_ID = "itel-owner-0001"

    val TABLE_SPECS_BY_NAME: Map<String, SyncTableSpec> = BUSINESS_TABLES.associateBy { it.name }

    val ALL_REMOTE_TABLES: List<String> =
        BUSINESS_TABLES.map { it.name } + listOf(TABLE_SETTINGS, TABLE_DELETED_RECORDS)

    /**
     * Full idempotent 360-degree PostgreSQL migration SQL for Supabase SQL Editor.
     * Covers all 18 business tables, business_settings, deleted_records tombstones,
     * RLS policies, and supabase_realtime publication.
     */
    val FULL_MIGRATION_SQL: String = """
        -- FIROZA ENTERPRISE — 360° Supabase Cloud Schema & Realtime Migration
        -- Run once in Supabase Dashboard -> SQL Editor

        CREATE TABLE IF NOT EXISTS public.users (
            id TEXT PRIMARY KEY,
            email TEXT NOT NULL UNIQUE,
            password_hash TEXT NOT NULL,
            full_name TEXT NOT NULL,
            phone TEXT,
            role TEXT NOT NULL DEFAULT 'salesman',
            active BOOLEAN NOT NULL DEFAULT TRUE,
            perm_sales BOOLEAN NOT NULL DEFAULT TRUE,
            perm_returns BOOLEAN NOT NULL DEFAULT TRUE,
            perm_retailer_manage BOOLEAN NOT NULL DEFAULT TRUE,
            perm_collect_payment BOOLEAN NOT NULL DEFAULT TRUE,
            monthly_target DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            commission_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.products (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            model TEXT,
            selling_price DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            cost_price DOUBLE PRECISION,
            is_smartphone BOOLEAN NOT NULL DEFAULT TRUE,
            stock_qty INTEGER NOT NULL DEFAULT 0,
            low_stock_threshold INTEGER NOT NULL DEFAULT 0,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.retailers (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            phone TEXT,
            address TEXT,
            salesman_id TEXT NOT NULL,
            credit_limit DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            default_discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            payment_due_days INTEGER NOT NULL DEFAULT 30,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.retailer_salesman_assignments (
            id TEXT PRIMARY KEY,
            retailer_id TEXT NOT NULL,
            salesman_id TEXT NOT NULL,
            brand_scope TEXT NOT NULL DEFAULT '',
            credit_limit DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            payment_due_days INTEGER NOT NULL DEFAULT 30,
            active BOOLEAN NOT NULL DEFAULT TRUE,
            assigned_by TEXT,
            created_at BIGINT NOT NULL,
            UNIQUE (retailer_id, salesman_id)
        );

        CREATE TABLE IF NOT EXISTS public.retailer_approval_requests (
            id TEXT PRIMARY KEY,
            retailer_id TEXT NOT NULL,
            requested_by TEXT NOT NULL,
            requested_by_name TEXT NOT NULL,
            current_credit_limit DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            proposed_credit_limit DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            current_discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            proposed_discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            current_payment_due_days INTEGER NOT NULL DEFAULT 30,
            proposed_payment_due_days INTEGER NOT NULL DEFAULT 30,
            reason TEXT NOT NULL DEFAULT '',
            status TEXT NOT NULL DEFAULT 'pending',
            reviewed_by TEXT,
            reviewed_by_name TEXT,
            review_note TEXT,
            created_at BIGINT NOT NULL,
            reviewed_at BIGINT
        );

        CREATE TABLE IF NOT EXISTS public.stock_receipts (
            id TEXT PRIMARY KEY,
            receipt_order BIGINT NOT NULL DEFAULT 0,
            product_id TEXT NOT NULL,
            supplier TEXT NOT NULL,
            purchase_reference TEXT,
            batch_reference TEXT,
            quantity_received INTEGER NOT NULL,
            quantity_remaining INTEGER NOT NULL,
            unit_cost DOUBLE PRECISION,
            received_on TEXT NOT NULL,
            note TEXT,
            created_by TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.imei_units (
            id TEXT PRIMARY KEY,
            imei TEXT NOT NULL UNIQUE,
            product_id TEXT NOT NULL,
            receipt_id TEXT,
            status TEXT NOT NULL DEFAULT 'in_stock',
            salesman_id TEXT,
            retailer_id TEXT,
            warranty_months INTEGER NOT NULL DEFAULT 12,
            sold_at BIGINT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.sales (
            id TEXT PRIMARY KEY,
            salesman_id TEXT NOT NULL,
            retailer_id TEXT NOT NULL,
            subtotal DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            discount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            delivery_charge DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            total DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            paid DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.stock_movements (
            id TEXT PRIMARY KEY,
            salesman_id TEXT NOT NULL,
            product_id TEXT NOT NULL,
            kind TEXT NOT NULL,
            qty INTEGER NOT NULL,
            unit_price DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            unit_cost DOUBLE PRECISION,
            receipt_id TEXT,
            imei TEXT,
            sale_id TEXT,
            retailer_id TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.retailer_payments (
            id TEXT PRIMARY KEY,
            retailer_id TEXT NOT NULL,
            salesman_id TEXT NOT NULL,
            amount DOUBLE PRECISION NOT NULL,
            note TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.supplier_payments (
            id TEXT PRIMARY KEY,
            supplier TEXT NOT NULL,
            amount DOUBLE PRECISION NOT NULL,
            note TEXT,
            received_by TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.deposits (
            id TEXT PRIMARY KEY,
            salesman_id TEXT NOT NULL,
            amount DOUBLE PRECISION NOT NULL,
            note TEXT,
            received_by TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.expenses (
            id TEXT PRIMARY KEY,
            category TEXT NOT NULL,
            title TEXT NOT NULL,
            amount DOUBLE PRECISION NOT NULL,
            salesman_id TEXT,
            spent_on TEXT NOT NULL,
            note TEXT,
            created_by TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.sales_returns (
            id TEXT PRIMARY KEY,
            sale_id TEXT NOT NULL,
            retailer_id TEXT NOT NULL,
            salesman_id TEXT NOT NULL,
            product_id TEXT NOT NULL,
            imei TEXT,
            qty INTEGER NOT NULL DEFAULT 1,
            refund_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            resolution TEXT NOT NULL DEFAULT 'refund_stock',
            replacement_imei TEXT,
            note TEXT,
            created_by TEXT NOT NULL DEFAULT '',
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.purchase_returns (
            id TEXT PRIMARY KEY,
            supplier TEXT NOT NULL,
            product_id TEXT NOT NULL,
            receipt_id TEXT,
            imei TEXT,
            qty INTEGER NOT NULL DEFAULT 1,
            credit_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
            note TEXT,
            created_by TEXT NOT NULL DEFAULT '',
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.dealer_blocks (
            retailer_id TEXT PRIMARY KEY,
            blocked BOOLEAN NOT NULL DEFAULT FALSE,
            confirmed_by TEXT NOT NULL DEFAULT '',
            confirmed_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.dealer_risk_assessments (
            retailer_id TEXT PRIMARY KEY,
            score INTEGER NOT NULL DEFAULT 0,
            reason_bn TEXT NOT NULL DEFAULT '',
            reason_en TEXT NOT NULL DEFAULT '',
            action_bn TEXT NOT NULL DEFAULT '',
            action_en TEXT NOT NULL DEFAULT '',
            assessed_at BIGINT NOT NULL,
            assessed_by TEXT NOT NULL DEFAULT '',
            model TEXT NOT NULL DEFAULT 'local-rules-v1',
            facts_json TEXT NOT NULL DEFAULT '{}'
        );

        CREATE TABLE IF NOT EXISTS public.business_audit (
            id TEXT PRIMARY KEY,
            actor TEXT NOT NULL,
            action TEXT NOT NULL,
            entity TEXT,
            entity_id TEXT,
            reason TEXT,
            before_data TEXT,
            after_data TEXT,
            created_at BIGINT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS public.business_settings (
            id TEXT PRIMARY KEY DEFAULT 'global',
            lang TEXT NOT NULL DEFAULT 'bn',
            overdue_days INTEGER NOT NULL DEFAULT 30,
            alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
            pin_hash TEXT DEFAULT '',
            pin_lock_on_launch BOOLEAN NOT NULL DEFAULT FALSE,
            business_info_json JSONB NOT NULL DEFAULT '{}'::jsonb,
            updated_at BIGINT NOT NULL DEFAULT 0
        );

        CREATE TABLE IF NOT EXISTS public.deleted_records (
            id TEXT PRIMARY KEY,
            table_name TEXT NOT NULL,
            record_id TEXT NOT NULL,
            deleted_at BIGINT NOT NULL
        );

        CREATE INDEX IF NOT EXISTS idx_deleted_records_deleted_at ON public.deleted_records (deleted_at DESC);
        CREATE INDEX IF NOT EXISTS idx_stock_movements_sale_id ON public.stock_movements (sale_id);
        CREATE INDEX IF NOT EXISTS idx_imei_units_product_status ON public.imei_units (product_id, status);
        CREATE INDEX IF NOT EXISTS idx_sales_retailer_salesman ON public.sales (retailer_id, salesman_id);

        DO $$
        DECLARE
            t TEXT;
            tables TEXT[] := ARRAY[
                'users', 'products', 'retailers', 'retailer_salesman_assignments',
                'retailer_approval_requests', 'stock_receipts', 'imei_units', 'sales',
                'stock_movements', 'retailer_payments', 'supplier_payments', 'deposits',
                'expenses', 'sales_returns', 'purchase_returns', 'dealer_blocks',
                'dealer_risk_assessments', 'business_audit', 'business_settings', 'deleted_records'
            ];
        BEGIN
            FOREACH t IN ARRAY tables LOOP
                EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', t);
                EXECUTE format('DROP POLICY IF EXISTS firoza_sync_all ON public.%I', t);
                EXECUTE format('CREATE POLICY firoza_sync_all ON public.%I FOR ALL USING (true) WITH CHECK (true)', t);
                BEGIN
                    EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', t);
                EXCEPTION WHEN duplicate_object THEN
                    NULL;
                END;
            END LOOP;
        END $$;
    """.trimIndent()
}
