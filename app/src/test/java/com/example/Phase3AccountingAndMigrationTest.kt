package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FirozaDatabase
import com.example.data.local.LiveAccountingStore
import com.example.data.local.RetailerEntity
import com.example.data.local.SaleEntity
import com.example.data.local.TroyeeArchiveCache
import com.example.data.remote.SupabaseSchema
import com.example.data.repository.FirozaRepository
import com.example.domain.LiveVoucherLine
import com.example.domain.LiveVoucherType
import com.example.domain.PartyRoleType
import com.example.domain.TroyeeCompanyInfo
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeSalesInvoiceRow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3AccountingAndMigrationTest {

    private lateinit var app: FirozaApplication
    private lateinit var db: FirozaDatabase
    private lateinit var repo: FirozaRepository

    private fun makeImei(prefix14: String): String {
        require(prefix14.length == 14 && prefix14.all { it.isDigit() })
        var sum = 0
        for (i in 0 until 14) {
            var d = prefix14[i] - '0'
            if (i % 2 == 1) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        val check = (10 - (sum % 10)) % 10
        return prefix14 + check.toString()
    }

    @Before
    fun setup() = runTest {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, FirozaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FirozaRepository(db, app.preferences)
        repo.ensureSeededAccounts()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `live voucher enforces balance, supports edit void and net impact`() {
        val store = LiveAccountingStore(app)
        var failed = false
        try {
            store.addVoucher(
                voucherType = LiveVoucherType.JOURNAL,
                voucherDate = "2026-12-26",
                narration = "Unbalanced test",
                rawLines = listOf(
                    LiveVoucherLine("l1", "Cash in Hand", debit = 1000.0),
                    LiveVoucherLine("l2", "Sales Account", credit = 900.0)
                )
            )
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue("Unbalanced voucher must throw", failed)

        val saved = store.addVoucher(
            voucherType = LiveVoucherType.RECEIPT,
            voucherDate = "2026-12-26",
            narration = "Collection",
            rawLines = listOf(
                LiveVoucherLine("l1", "Cash in Hand", debit = 5000.0),
                LiveVoucherLine("l2", "E Samprity BD LTD", credit = 5000.0)
            )
        )
        assertEquals(5000.0, saved.totalDebit, 0.001)

        val updated = store.updateVoucher(
            voucherId = saved.id,
            voucherType = LiveVoucherType.RECEIPT,
            voucherDate = "2026-12-26",
            narration = "Updated collection",
            rawLines = listOf(
                LiveVoucherLine("l1", "Cash in Hand", debit = 7500.0),
                LiveVoucherLine("l2", "E Samprity BD LTD", credit = 7500.0)
            )
        )
        assertEquals(7500.0, updated.totalDebit, 0.001)
        val impact = store.computeLedgerNetImpact()
        assertEquals(7500.0, impact["Cash in Hand"] ?: 0.0, 0.001)
        assertEquals(-7500.0, impact["E Samprity BD LTD"] ?: 0.0, 0.001)

        store.setVoucherVoided(saved.id, true)
        assertTrue(store.computeLedgerNetImpact().isEmpty())

        val adj = store.addAdjustment(
            date = "2026-12-26",
            partyName = "Apex Mobile",
            invoiceRef = "SI-101",
            roleType = PartyRoleType.DUAL_ROLE,
            bonusQty = 3,
            otherLessAmount = 250.0,
            contraAmount = 1000.0,
            note = "Dual settle"
        )
        assertEquals(3, adj.bonusQty)
        assertTrue(store.loadSnapshot().dualRoleParties.any { it.partyName == "Apex Mobile" })
    }

    @Test
    fun `troyee archive cache stores and restores overview and sales list`() {
        val cache = TroyeeArchiveCache(app)
        cache.saveOverview(
            company = TroyeeCompanyInfo("co1", "itel BD", "Dhaka", null, "BDT", "Troyee 2.4", null),
            reconRows = listOf(TroyeeReconciliationRow("troyee_sales_invoices", 1338.0, 71765737.20)),
            financialRows = emptyList()
        )
        val ov = cache.loadOverview()
        assertNotNull(ov)
        assertEquals("itel BD", ov?.company?.name)
        assertEquals(1338.0, ov?.reconRows?.firstOrNull()?.countVal ?: 0.0, 0.01)

        cache.saveSales(
            items = listOf(
                TroyeeSalesInvoiceRow("s1", "SI-1", "2026-12-01", "Cash", null, null, null, 2, 0, 1000.0, 0.0, 0.0, 1000.0)
            ),
            totalCount = 1338
        )
        val (sales, total) = cache.loadSales()!!
        assertEquals(1338, total)
        assertEquals("SI-1", sales.items.first().invoiceNo)
    }

    @Test
    fun `bulk SR reassignment updates opening balance attribution and contact enrichment preserves fields`() = runTest {
        val admin = db.userDao().getAll().first { it.role == "admin" }
        repo.createSalesman(admin.id, "Rahim SR", "01711112222", "rahim@firoza.test", "SecurePass1234!")
        val sr = db.userDao().getByEmail("rahim@firoza.test")!!
        val retId = "ret-import-1"
        db.retailerDao().insert(
            RetailerEntity(
                id = retId,
                name = "Test Shop",
                phone = null,
                address = null,
                salesmanId = SupabaseSchema.TROYEE_FALLBACK_OWNER_ID,
                createdAt = 1000L
            )
        )
        db.saleDao().insert(
            SaleEntity(
                id = "${SupabaseSchema.TROYEE_OPENING_SALE_PREFIX}001",
                retailerId = retId,
                salesmanId = SupabaseSchema.TROYEE_FALLBACK_OWNER_ID,
                total = 12000.0,
                paid = 0.0,
                createdAt = 1000L
            )
        )

        val reassigned = repo.bulkReassignRetailersToSalesman(
            actorId = admin.id,
            retailerIds = listOf(retId),
            targetSalesmanId = sr.id,
            reason = "Assign opening customer",
            reassignOpeningBalances = true
        )
        assertEquals(1, reassigned)
        assertEquals(sr.id, db.retailerDao().getById(retId)?.salesmanId)
        assertEquals(sr.id, db.saleDao().getByRetailer(retId).first().salesmanId)

        val enriched = repo.bulkUpdateRetailerContacts(
            actorId = admin.id,
            updates = listOf(Triple(retId, "01800000000", "Gulshan"))
        )
        assertEquals(1, enriched)
        val updatedRet = db.retailerDao().getById(retId)!!
        assertEquals("01800000000", updatedRet.phone)
        assertEquals("Gulshan", updatedRet.address)
    }

    @Test
    fun `partial IMEI conversion splits remaining non-IMEI qty and preserves total stock`() = runTest {
        val admin = db.userDao().getAll().first { it.role == "admin" }
        repo.addProduct(admin.id, "itel A80", "A80", 12000.0, isSmartphone = false)
        val p = db.productDao().getAll().first { it.name == "itel A80" }
        repo.receiveStock(
            actorId = admin.id,
            productId = p.id,
            imeis = emptyList(),
            quantity = 5,
            supplier = "E Samprity BD LTD",
            purchaseReference = "PO-INIT",
            batchReference = null,
            unitCost = 10000.0,
            receivedOn = "2026-12-26",
            note = "Opening"
        )
        val im1 = makeImei("35678901234561")
        val im2 = makeImei("35678901234562")
        repo.convertProductToImeiTracked(
            actorId = admin.id,
            productId = p.id,
            imeis = listOf(im1, im2),
            warrantyMonths = 12,
            note = "Partial batch"
        )
        val rows = repo.observeProductStockRows().first()
        val converted = rows.first { it.id == p.id }
        val remainder = rows.first { it.id != p.id && it.name.contains("Non-IMEI Remaining") }
        assertTrue(converted.isSmartphone)
        assertEquals(2, converted.stockQty)
        assertFalse(remainder.isSmartphone)
        assertEquals(3, remainder.stockQty)
        assertEquals(5, converted.stockQty + remainder.stockQty)
    }
}
