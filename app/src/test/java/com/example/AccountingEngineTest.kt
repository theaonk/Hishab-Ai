package com.example

import com.example.core.AppLanguage
import com.example.core.formatTaka
import com.example.core.parseLocalizedDouble
import com.example.core.toBanglaDigits
import com.example.domain.AccountCategory
import com.example.domain.AccountingEngine
import com.example.domain.AccountingTransaction
import com.example.domain.BusinessProfile
import com.example.domain.Party
import com.example.domain.PartyType
import com.example.domain.PaymentMethod
import com.example.domain.Product
import com.example.domain.TimePeriodFilter
import com.example.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingEngineTest {

    @Test
    fun allTransactionTypesMaintainDoubleEntryBalance() {
        val sampleTransactions = TransactionType.entries.map { type ->
            AccountingTransaction(
                id = "tx_${type.name}",
                clientTxId = "client_${type.name}",
                txType = type.name,
                amount = 1000.0,
                cogsAmount = if (type == TransactionType.SALE) 650.0 else 0.0,
                paidAmount = 700.0,
                dueAmount = 300.0,
                paymentMethod = PaymentMethod.CASH.name
            )
        }

        for (tx in sampleTransactions) {
            val lines = AccountingEngine.generateJournalLines(tx)
            assertTrue("Expected journal lines for ${tx.txType}", lines.isNotEmpty())
            val totalDebit = lines.sumOf { it.debit }
            val totalCredit = lines.sumOf { it.credit }
            assertEquals(
                "Debits must equal credits for ${tx.txType}",
                totalDebit,
                totalCredit,
                0.001
            )
        }
    }

    @Test
    fun inventoryPurchaseIsCapitalizedAndNotTreatedAsImmediateExpense() {
        val now = 1_770_000_000_000L
        val business = BusinessProfile(
            id = "biz1",
            businessName = "রহমান স্টোর",
            openingCash = 5_000.0
        )
        val products = listOf(
            Product(
                id = "p1",
                nameBn = "সয়াবিন তেল",
                unit = "লিটার",
                purchasePrice = 140.0,
                sellingPrice = 180.0,
                stockQuantity = 10.0,
                openingStock = 5.0
            )
        )
        val transactions = listOf(
            // Purchase 500 BDT stock in cash: decreases cash, increases inventory, NOT P&L expense
            AccountingTransaction(
                id = "t1",
                clientTxId = "c1",
                txType = TransactionType.PURCHASE.name,
                amount = 500.0,
                paidAmount = 500.0,
                dueAmount = 0.0,
                txDateMillis = now
            ),
            // Sell 1 liter oil at 180 BDT (COGS 140 BDT) -> Gross profit 40 BDT
            AccountingTransaction(
                id = "t2",
                clientTxId = "c2",
                txType = TransactionType.SALE.name,
                amount = 180.0,
                cogsAmount = 140.0,
                quantity = 1.0,
                paidAmount = 180.0,
                dueAmount = 0.0,
                productId = "p1",
                productName = "সয়াবিন তেল",
                txDateMillis = now
            ),
            // Operating expense 20 BDT (e.g., tea/transport)
            AccountingTransaction(
                id = "t3",
                clientTxId = "c3",
                txType = TransactionType.EXPENSE.name,
                amount = 20.0,
                paidAmount = 20.0,
                dueAmount = 0.0,
                category = "চা-নাস্তা",
                txDateMillis = now
            )
        )

        val summary = AccountingEngine.computeSummary(
            business = business,
            transactions = transactions,
            products = products,
            parties = listOf(
                Party(id = "c1", name = "করিম", partyType = PartyType.CUSTOMER.name, balanceDue = 300.0),
                Party(id = "s1", name = "আলী ট্রেডার্স", partyType = PartyType.SUPPLIER.name, balanceDue = 150.0)
            ),
            nowMillis = now
        )

        assertEquals(180.0, summary.todaySales, 0.001)
        assertEquals(20.0, summary.todayExpenses, 0.001)
        // Today net cash movement = +180 - 500 - 20 = -340
        assertEquals(-340.0, summary.todayNetCashMovement, 0.001)
        // Current cash balance = 5000 + 180 - 500 - 20 = 4660
        assertEquals(4_660.0, summary.currentCashBalance, 0.001)
        // Yearly Revenue = 180, COGS = 140 -> Gross Profit = 40, OpEx = 20 -> Net Profit = 20
        assertEquals(180.0, summary.yearlyRevenue, 0.001)
        assertEquals(140.0, summary.yearlyCogs, 0.001)
        assertEquals(40.0, summary.yearlyGrossProfit, 0.001)
        assertEquals(20.0, summary.yearlyOperatingExpenses, 0.001)
        assertEquals(20.0, summary.yearlyNetProfit, 0.001)
        assertEquals(300.0, summary.outstandingCustomerDues, 0.001)
        assertEquals(150.0, summary.outstandingSupplierDues, 0.001)

        // Verify trial balance sums balance globally
        val totalTrialDebits = summary.trialBalanceLines.values.sumOf { it.first }
        val totalTrialCredits = summary.trialBalanceLines.values.sumOf { it.second }
        assertEquals(totalTrialDebits, totalTrialCredits, 0.001)
        assertTrue((summary.trialBalanceLines[AccountCategory.INVENTORY]?.first ?: 0.0) >= 500.0)
    }

    @Test
    fun duplicateDetectionCatchesRapidIdenticalSubmission() {
        val now = 1_770_000_000_000L
        val existing = listOf(
            AccountingTransaction(
                id = "t1",
                clientTxId = "uuid-1",
                txType = TransactionType.SALE.name,
                amount = 180.0,
                productName = "তেল",
                txDateMillis = now
            )
        )
        val rapidRepeat = AccountingTransaction(
            clientTxId = "uuid-2",
            txType = TransactionType.SALE.name,
            amount = 180.0,
            productName = "তেল",
            txDateMillis = now + 15_000L
        )
        val distinct = AccountingTransaction(
            clientTxId = "uuid-3",
            txType = TransactionType.SALE.name,
            amount = 250.0,
            productName = "তেল",
            txDateMillis = now + 15_000L
        )

        assertTrue(AccountingEngine.isDuplicateCandidate(rapidRepeat, existing))
        assertFalse(AccountingEngine.isDuplicateCandidate(distinct, existing))
    }

    @Test
    fun banglaAndEnglishNumbersFormatAndParseCorrectly() {
        assertEquals("৳১,৮০০", formatTaka(1800.0, AppLanguage.BN))
        assertEquals("৳1,800", formatTaka(1800.0, AppLanguage.EN))
        assertEquals("১৮০", "180".toBanglaDigits())
        assertEquals(1850.5, parseLocalizedDouble("৳১,৮৫০.৫") ?: 0.0, 0.001)
    }

    @Test
    fun periodBreakdownSupportsHourlyDailyWeeklyMonthlyLastNMonthsAndYearlyWithLosses() {
        val now = 1_770_000_000_000L
        val twoHoursAgo = now - 2L * 3_600_000L
        val threeDaysAgo = now - 3L * 86_400_000L
        val sixtyFiveDaysAgo = now - 65L * 86_400_000L
        val twoHundredDaysAgo = now - 200L * 86_400_000L

        val txs = listOf(
            // Two hours ago: sale 100 (COGS 40), expense 100 -> Net loss 40 in last 24h!
            AccountingTransaction(id = "h1", clientTxId = "ch1", txType = TransactionType.SALE.name, amount = 100.0, cogsAmount = 40.0, txDateMillis = twoHoursAgo),
            AccountingTransaction(id = "h2", clientTxId = "ch2", txType = TransactionType.EXPENSE.name, amount = 100.0, txDateMillis = twoHoursAgo),
            // 3 days ago: sale 500 (COGS 200) -> +300 net
            AccountingTransaction(id = "w1", clientTxId = "cw1", txType = TransactionType.SALE.name, amount = 500.0, cogsAmount = 200.0, txDateMillis = threeDaysAgo),
            // 65 days ago (~2+ months ago): sale 800 (COGS 300), expense 50 -> +450 net
            AccountingTransaction(id = "m3_1", clientTxId = "cm3_1", txType = TransactionType.SALE.name, amount = 800.0, cogsAmount = 300.0, txDateMillis = sixtyFiveDaysAgo),
            AccountingTransaction(id = "m3_2", clientTxId = "cm3_2", txType = TransactionType.EXPENSE.name, amount = 50.0, txDateMillis = sixtyFiveDaysAgo),
            // 200 days ago (~7 months ago): expense 1000
            AccountingTransaction(id = "y1", clientTxId = "cy1", txType = TransactionType.EXPENSE.name, amount = 1000.0, txDateMillis = twoHundredDaysAgo)
        )

        val hourly = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.Hourly, now)
        assertEquals(24, hourly.series.size)
        assertEquals(100.0, hourly.revenue, 0.001)
        assertEquals(100.0, hourly.expenses, 0.001)
        assertEquals(0.0, hourly.profitAmount, 0.001)
        assertEquals(40.0, hourly.lossAmount, 0.001)

        val weekly = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.Weekly, now)
        assertEquals(4, weekly.series.size)
        assertEquals(600.0, weekly.revenue, 0.001)
        assertEquals(100.0, weekly.expenses, 0.001)
        assertEquals(260.0, weekly.profitAmount, 0.001)
        assertEquals(0.0, weekly.lossAmount, 0.001)

        val last1Month = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.LastMonths(1), now)
        assertEquals(600.0, last1Month.revenue, 0.001)

        val last3Months = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.LastMonths(3), now)
        assertEquals(3, last3Months.series.size)
        assertEquals(1400.0, last3Months.revenue, 0.001)
        assertEquals(150.0, last3Months.expenses, 0.001)

        val last8Months = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.LastMonths(8), now)
        assertEquals(8, last8Months.series.size)
        assertEquals(1150.0, last8Months.expenses, 0.001)
        assertEquals(290.0, last8Months.lossAmount, 0.001)

        val yearly = AccountingEngine.computePeriodBreakdown(txs, TimePeriodFilter.Yearly, now)
        assertEquals(12, yearly.series.size)
        assertEquals(1400.0, yearly.revenue, 0.001)
        assertEquals(1150.0, yearly.expenses, 0.001)
        assertEquals(290.0, yearly.lossAmount, 0.001)
        assertEquals(16, TimePeriodFilter.allPresets.size)
    }
}
