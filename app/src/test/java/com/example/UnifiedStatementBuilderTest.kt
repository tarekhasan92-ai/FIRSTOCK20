package com.example

import com.example.domain.RetailerLedgerEntry
import com.example.domain.StatementSource
import com.example.domain.TroyeeCashBookRow
import com.example.domain.TroyeeCustomerRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.domain.UnifiedStatementBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedStatementBuilderTest {

    @Test
    fun `merges historical and live entries without double counting opening checkpoints`() {
        val master = TroyeeCustomerRow(
            id = "cust-1",
            name = "AB Telecom",
            accountGroup = "Sundry Debtors",
            phone = null,
            mobile = "01711111111",
            address = "Konabari",
            openingBalance = 1000.0,
            transactionDebit = 5000.0,
            transactionCredit = 3000.0,
            closingDebit = 3000.0,
            closingCredit = 0.0,
            balanceType = "Dr"
        )
        val sales = listOf(
            TroyeeSalesInvoiceRow(
                id = "si-1", invoiceNo = "SI-101", invoiceDate = "2026-12-10",
                partyName = "AB Telecom", customerId = "cust-1", supplierId = null,
                voucherId = null, totalQty = 5, bonusQty = 1, grossAmount = 5000.0,
                otherLessAmount = 0.0, vatAmount = 0.0, totalAmount = 5000.0
            )
        )
        val cashBook = listOf(
            TroyeeCashBookRow(
                id = "cb-1", accountName = "Cash in Hand", entryDate = "2026-12-15",
                particularName = "AB Telecom", voucherType = "receipt", voucherNo = "RC-5",
                debit = 3000.0, credit = 0.0
            )
        )
        val live = listOf(
            // Checkpoint rows MUST be ignored
            RetailerLedgerEntry(
                id = "tr-open-dr-cust-1", entryType = "sale", createdAt = 1797962400000L,
                total = 3000.0, paid = 0.0, amount = null, note = "Opening", isOpeningBalance = true
            ),
            RetailerLedgerEntry(
                id = "tr-open-cr-cust-1", entryType = "payment", createdAt = 1797962400000L,
                total = null, paid = null, amount = 500.0, note = "Opening Cr"
            ),
            // Real post-migration transactions
            RetailerLedgerEntry(
                id = "sale-live-1", entryType = "sale", createdAt = 1798200000000L,
                total = 2000.0, paid = 500.0, amount = null, note = "New order", salesmanName = "Rahim"
            ),
            RetailerLedgerEntry(
                id = "pay-live-1", entryType = "payment", createdAt = 1798250000000L,
                total = null, paid = null, amount = 400.0, note = "Cash collected", salesmanName = "Rahim"
            ),
            RetailerLedgerEntry(
                id = "ret-live-1", entryType = "return", createdAt = 1798260000000L,
                total = null, paid = null, amount = 100.0, note = "Defective", productName = "A80"
            )
        )

        val stmt = UnifiedStatementBuilder.buildCustomerStatement(
            customerName = "AB Telecom",
            customerMaster = master,
            salesInvoices = sales,
            cashBookEntries = cashBook,
            liveLedgerEntries = live
        )

        // Ensure checkpoint rows are excluded
        assertFalse(stmt.lines.any { it.id.contains("tr-open-") })
        assertTrue(stmt.lines.any { it.source == StatementSource.HISTORICAL })
        assertTrue(stmt.lines.any { it.source == StatementSource.LIVE })

        // Authoritative balance = histClosing (3000) + liveSales (2000) - liveCredits (500 + 400 + 100) = 4000
        assertEquals(3000.0, stmt.historicalClosingDr, 0.001)
        assertEquals(2000.0, stmt.liveSalesDebit, 0.001)
        assertEquals(1000.0, stmt.livePaymentsCredit, 0.001)
        assertEquals(4000.0, stmt.authoritativeCurrentBalanceDr, 0.001)

        // Running balance on newest (first in reversed display list):
        // opening(1000) + 5000 - 3000 + 2000 - 500 - 400 - 100 = 4000
        assertEquals(4000.0, stmt.lines.first().runningBalanceDr, 0.001)
    }
}
