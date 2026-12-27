package com.example.domain

import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.toBanglaDigits
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

enum class AccountCategory(val labelBn: String, val labelEn: String) {
    CASH_AND_BANK("নগদ ও ব্যাংক", "Cash & Bank"),
    ACCOUNTS_RECEIVABLE("প্রাপ্য হিসাব (বাকি)", "Accounts Receivable"),
    INVENTORY("মজুদ পণ্য", "Inventory"),
    ACCOUNTS_PAYABLE("প্রদেয় হিসাব (দেনা)", "Accounts Payable"),
    LOANS_PAYABLE("ঋণ দায়", "Loans Payable"),
    OWNERS_CAPITAL("মালিকের মূলধন", "Owner's Capital"),
    OWNERS_DRAWINGS("মালিকের উত্তোলন", "Owner's Drawings"),
    REVENUE("বিক্রয় ও আয়", "Sales & Revenue"),
    COGS("বিক্রিত পণ্যের ব্যয় (COGS)", "Cost of Goods Sold"),
    OPERATING_EXPENSES("পরিচালন খরচ", "Operating Expenses")
}

data class JournalLine(
    val account: AccountCategory,
    val debit: Double = 0.0,
    val credit: Double = 0.0
)

data class ChartPoint(
    val label: String,
    val primaryValue: Double,
    val secondaryValue: Double = 0.0,
    val tertiaryValue: Double = 0.0
)

sealed class TimePeriodFilter {
    data object Hourly : TimePeriodFilter()
    data object Daily : TimePeriodFilter()
    data object Weekly : TimePeriodFilter()
    data object Monthly : TimePeriodFilter()
    data class LastMonths(val months: Int) : TimePeriodFilter()
    data object Yearly : TimePeriodFilter()

    fun label(language: AppLanguage): String = when (this) {
        Hourly -> bi("ঘণ্টা (২৪ ঘণ্টা)", "Hourly (24h)", language)
        Daily -> bi("দৈনিক", "Daily", language)
        Weekly -> bi("সাপ্তাহিক", "Weekly", language)
        Monthly -> bi("মাসিক", "Monthly", language)
        is LastMonths -> bi("গত ${months.toString().toBanglaDigits()} মাস", "Last ${months}M", language)
        Yearly -> bi("বাৎসরিক", "Yearly", language)
    }

    fun shortLabel(language: AppLanguage): String = when (this) {
        Hourly -> bi("ঘণ্টা", "Hourly", language)
        Daily -> bi("দৈনিক", "Daily", language)
        Weekly -> bi("সাপ্তাহিক", "Weekly", language)
        Monthly -> bi("মাসিক", "Monthly", language)
        is LastMonths -> bi("${months.toString().toBanglaDigits()} মাস", "${months}M", language)
        Yearly -> bi("বাৎসরিক", "Yearly", language)
    }

    companion object {
        val allPresets: List<TimePeriodFilter>
            get() = listOf(Hourly, Daily, Weekly, Monthly) +
                (1..11).map { LastMonths(it) } +
                listOf(Yearly)
    }
}

data class PeriodFinancialBreakdown(
    val period: TimePeriodFilter = TimePeriodFilter.Monthly,
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val revenue: Double = 0.0,
    val cogs: Double = 0.0,
    val grossProfit: Double = 0.0,
    val expenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val profitAmount: Double = 0.0,
    val lossAmount: Double = 0.0,
    val purchases: Double = 0.0,
    val cashInflow: Double = 0.0,
    val cashOutflow: Double = 0.0,
    val profitMarginPercent: Double = 0.0,
    val transactionCount: Int = 0,
    val series: List<ChartPoint> = emptyList(),
    val expenseCategories: List<ExpenseBreakdown> = emptyList()
)

data class ProductPerformance(
    val product: Product,
    val unitsSold: Double,
    val revenue: Double,
    val estimatedProfit: Double
)

data class ExpenseBreakdown(
    val category: String,
    val amount: Double,
    val sharePercent: Double
)

data class FinancialSummary(
    val todaySales: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val todayCashInflow: Double = 0.0,
    val todayCashOutflow: Double = 0.0,
    val todayNetCashMovement: Double = 0.0,
    val monthlySales: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val monthlyPurchases: Double = 0.0,
    val monthlyNetProfit: Double = 0.0,
    val yearlyRevenue: Double = 0.0,
    val yearlyCogs: Double = 0.0,
    val yearlyGrossProfit: Double = 0.0,
    val yearlyOperatingExpenses: Double = 0.0,
    val yearlyNetProfit: Double = 0.0,
    val yearlyLosses: Double = 0.0,
    val profitMarginPercent: Double = 0.0,
    val openingCash: Double = 0.0,
    val currentCashBalance: Double = 0.0,
    val totalCashInflows: Double = 0.0,
    val totalCashOutflows: Double = 0.0,
    val outstandingCustomerDues: Double = 0.0,
    val outstandingSupplierDues: Double = 0.0,
    val outstandingLoans: Double = 0.0,
    val ownerCapitalNet: Double = 0.0,
    val openingInventoryValue: Double = 0.0,
    val totalInventoryPurchases: Double = 0.0,
    val closingInventoryValue: Double = 0.0,
    val dailySalesSeries: List<ChartPoint> = emptyList(),
    val monthlyComparisonSeries: List<ChartPoint> = emptyList(),
    val profitTrendSeries: List<ChartPoint> = emptyList(),
    val expenseCategories: List<ExpenseBreakdown> = emptyList(),
    val topProducts: List<ProductPerformance> = emptyList(),
    val slowMovingProducts: List<ProductPerformance> = emptyList(),
    val lowStockProducts: List<Product> = emptyList(),
    val trialBalanceLines: Map<AccountCategory, Pair<Double, Double>> = emptyMap(),
    val completenessWarnings: List<String> = emptyList()
)

object AccountingEngine {

    /**
     * Produces deterministic double-entry journal lines for a single verified transaction.
     * Notice inventory purchases debit Inventory Asset (NOT Operating Expenses).
     */
    fun generateJournalLines(tx: AccountingTransaction): List<JournalLine> {
        if (tx.voided || tx.amount <= 0.0) return emptyList()
        val lines = mutableListOf<JournalLine>()
        val paid = tx.paidAmount.coerceIn(0.0, tx.amount)
        val due = (tx.amount - paid).coerceAtLeast(0.0)

        when (tx.typeEnum) {
            TransactionType.SALE -> {
                if (paid > 0) lines += JournalLine(AccountCategory.CASH_AND_BANK, debit = paid)
                if (due > 0) lines += JournalLine(AccountCategory.ACCOUNTS_RECEIVABLE, debit = due)
                lines += JournalLine(AccountCategory.REVENUE, credit = tx.amount)
                if (tx.cogsAmount > 0) {
                    lines += JournalLine(AccountCategory.COGS, debit = tx.cogsAmount)
                    lines += JournalLine(AccountCategory.INVENTORY, credit = tx.cogsAmount)
                }
            }

            TransactionType.PURCHASE -> {
                lines += JournalLine(AccountCategory.INVENTORY, debit = tx.amount)
                if (paid > 0) lines += JournalLine(AccountCategory.CASH_AND_BANK, credit = paid)
                if (due > 0) lines += JournalLine(AccountCategory.ACCOUNTS_PAYABLE, credit = due)
            }

            TransactionType.EXPENSE -> {
                lines += JournalLine(AccountCategory.OPERATING_EXPENSES, debit = tx.amount)
                if (paid > 0) lines += JournalLine(AccountCategory.CASH_AND_BANK, credit = paid)
                if (due > 0) lines += JournalLine(AccountCategory.ACCOUNTS_PAYABLE, credit = due)
            }

            TransactionType.INCOME -> {
                if (paid > 0) lines += JournalLine(AccountCategory.CASH_AND_BANK, debit = paid)
                if (due > 0) lines += JournalLine(AccountCategory.ACCOUNTS_RECEIVABLE, debit = due)
                lines += JournalLine(AccountCategory.REVENUE, credit = tx.amount)
            }

            TransactionType.CUSTOMER_PAYMENT -> {
                lines += JournalLine(AccountCategory.CASH_AND_BANK, debit = tx.amount)
                lines += JournalLine(AccountCategory.ACCOUNTS_RECEIVABLE, credit = tx.amount)
            }

            TransactionType.SUPPLIER_PAYMENT -> {
                lines += JournalLine(AccountCategory.ACCOUNTS_PAYABLE, debit = tx.amount)
                lines += JournalLine(AccountCategory.CASH_AND_BANK, credit = tx.amount)
            }

            TransactionType.LOAN_TAKEN -> {
                lines += JournalLine(AccountCategory.CASH_AND_BANK, debit = tx.amount)
                lines += JournalLine(AccountCategory.LOANS_PAYABLE, credit = tx.amount)
            }

            TransactionType.LOAN_REPAYMENT -> {
                lines += JournalLine(AccountCategory.LOANS_PAYABLE, debit = tx.amount)
                lines += JournalLine(AccountCategory.CASH_AND_BANK, credit = tx.amount)
            }

            TransactionType.OWNER_DEPOSIT -> {
                lines += JournalLine(AccountCategory.CASH_AND_BANK, debit = tx.amount)
                lines += JournalLine(AccountCategory.OWNERS_CAPITAL, credit = tx.amount)
            }

            TransactionType.OWNER_WITHDRAWAL -> {
                lines += JournalLine(AccountCategory.OWNERS_DRAWINGS, debit = tx.amount)
                lines += JournalLine(AccountCategory.CASH_AND_BANK, credit = tx.amount)
            }

            TransactionType.INVENTORY_ADJUSTMENT -> {
                lines += JournalLine(AccountCategory.INVENTORY, debit = tx.amount)
                lines += JournalLine(AccountCategory.OWNERS_CAPITAL, credit = tx.amount)
            }
        }
        return lines
    }

    fun isDuplicateCandidate(
        candidate: AccountingTransaction,
        existing: List<AccountingTransaction>,
        windowMillis: Long = 60_000L
    ): Boolean {
        return existing.any { tx ->
            !tx.voided &&
                tx.clientTxId == candidate.clientTxId ||
                (!tx.voided &&
                    tx.txType == candidate.txType &&
                    abs(tx.amount - candidate.amount) < 0.01 &&
                    tx.productName.orEmpty().equals(candidate.productName.orEmpty(), ignoreCase = true) &&
                    tx.partyName.orEmpty().equals(candidate.partyName.orEmpty(), ignoreCase = true) &&
                    abs(tx.txDateMillis - candidate.txDateMillis) <= windowMillis)
        }
    }

    fun computeSummary(
        business: BusinessProfile?,
        transactions: List<AccountingTransaction>,
        products: List<Product>,
        parties: List<Party>,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialSummary {
        val activeTx = transactions.filter { !it.voided }
        val openingCash = business?.openingCash ?: 0.0

        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = calNow.get(Calendar.YEAR)
        val currentMonth = calNow.get(Calendar.MONTH)
        val currentDayOfYear = calNow.get(Calendar.DAY_OF_YEAR)

        var todaySales = 0.0
        var todayExpenses = 0.0
        var todayInflow = 0.0
        var todayOutflow = 0.0

        var monthlySales = 0.0
        var monthlyExpenses = 0.0
        var monthlyPurchases = 0.0
        var monthlyCogs = 0.0

        var yearlyRevenue = 0.0
        var yearlyCogs = 0.0
        var yearlyOperatingExpenses = 0.0
        var totalPurchases = 0.0

        var totalCashInflows = 0.0
        var totalCashOutflows = 0.0
        var totalLoans = 0.0
        var netCapital = openingCash

        val trialBalance = mutableMapOf<AccountCategory, Pair<Double, Double>>()
        val expenseByCategory = mutableMapOf<String, Double>()

        val txCal = Calendar.getInstance()
        for (tx in activeTx) {
            txCal.timeInMillis = tx.txDateMillis
            val txYear = txCal.get(Calendar.YEAR)
            val txMonth = txCal.get(Calendar.MONTH)
            val txDayOfYear = txCal.get(Calendar.DAY_OF_YEAR)
            val isToday = txYear == currentYear && txDayOfYear == currentDayOfYear
            val isThisMonth = txYear == currentYear && txMonth == currentMonth
            val isThisYear = txYear == currentYear

            if (tx.amount.isNaN() || tx.amount <= 0.0) continue
            val type = tx.typeEnum
            val paid = tx.paidAmount.takeUnless { it.isNaN() }?.coerceIn(0.0, tx.amount) ?: 0.0

            // Double-entry aggregation
            for (line in generateJournalLines(tx)) {
                val prev = trialBalance[line.account] ?: (0.0 to 0.0)
                trialBalance[line.account] = (prev.first + line.debit) to (prev.second + line.credit)
            }

            // Cash flow movements
            val inflow = when (type) {
                TransactionType.SALE, TransactionType.INCOME -> paid
                TransactionType.CUSTOMER_PAYMENT, TransactionType.LOAN_TAKEN, TransactionType.OWNER_DEPOSIT -> tx.amount
                else -> 0.0
            }
            val outflow = when (type) {
                TransactionType.PURCHASE, TransactionType.EXPENSE -> paid
                TransactionType.SUPPLIER_PAYMENT, TransactionType.LOAN_REPAYMENT, TransactionType.OWNER_WITHDRAWAL -> tx.amount
                else -> 0.0
            }
            totalCashInflows += inflow
            totalCashOutflows += outflow
            if (isToday) {
                todayInflow += inflow
                todayOutflow += outflow
            }

            when (type) {
                TransactionType.SALE -> {
                    if (isToday) todaySales += tx.amount
                    if (isThisMonth) {
                        monthlySales += tx.amount
                        monthlyCogs += tx.cogsAmount
                    }
                    if (isThisYear) {
                        yearlyRevenue += tx.amount
                        yearlyCogs += tx.cogsAmount
                    }
                }
                TransactionType.INCOME -> {
                    if (isToday) todaySales += tx.amount
                    if (isThisMonth) monthlySales += tx.amount
                    if (isThisYear) yearlyRevenue += tx.amount
                }
                TransactionType.PURCHASE -> {
                    totalPurchases += tx.amount
                    if (isThisMonth) monthlyPurchases += tx.amount
                }
                TransactionType.EXPENSE -> {
                    if (isToday) todayExpenses += tx.amount
                    if (isThisMonth) monthlyExpenses += tx.amount
                    if (isThisYear) {
                        yearlyOperatingExpenses += tx.amount
                        val cat = tx.category?.takeIf { it.isNotBlank() } ?: "সাধারণ খরচ"
                        expenseByCategory[cat] = (expenseByCategory[cat] ?: 0.0) + tx.amount
                    }
                }
                TransactionType.LOAN_TAKEN -> totalLoans += tx.amount
                TransactionType.LOAN_REPAYMENT -> totalLoans = (totalLoans - tx.amount).coerceAtLeast(0.0)
                TransactionType.OWNER_DEPOSIT -> netCapital += tx.amount
                TransactionType.OWNER_WITHDRAWAL -> netCapital -= tx.amount
                else -> Unit
            }
        }

        val monthlyNetProfit = (monthlySales - monthlyCogs) - monthlyExpenses
        val yearlyGrossProfit = yearlyRevenue - yearlyCogs
        val yearlyNetProfit = yearlyGrossProfit - yearlyOperatingExpenses
        val yearlyLosses = if (yearlyNetProfit < 0) abs(yearlyNetProfit) else 0.0
        val profitMargin = if (yearlyRevenue > 0) (yearlyNetProfit / yearlyRevenue) * 100.0 else 0.0

        val currentCashBalance = openingCash + totalCashInflows - totalCashOutflows

        val customerDues = parties
            .filter { it.typeEnum == PartyType.CUSTOMER }
            .sumOf { it.balanceDue.coerceAtLeast(0.0) }
        val supplierDues = parties
            .filter { it.typeEnum == PartyType.SUPPLIER }
            .sumOf { it.balanceDue.coerceAtLeast(0.0) }

        val openingInventoryValue = products.sumOf { it.openingStock * it.purchasePrice }
        val closingInventoryValue = products.sumOf { it.stockQuantity * it.purchasePrice }

        // 7-day daily sales bar series
        val dailySeries = (6 downTo 0).map { offset ->
            val dayCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val y = dayCal.get(Calendar.YEAR)
            val d = dayCal.get(Calendar.DAY_OF_YEAR)
            val label = String.format(Locale.US, "%02d/%02d", dayCal.get(Calendar.DAY_OF_MONTH), dayCal.get(Calendar.MONTH) + 1)
            var daySales = 0.0
            var dayExpense = 0.0
            for (tx in activeTx) {
                txCal.timeInMillis = tx.txDateMillis
                if (txCal.get(Calendar.YEAR) == y && txCal.get(Calendar.DAY_OF_YEAR) == d) {
                    if (tx.typeEnum == TransactionType.SALE || tx.typeEnum == TransactionType.INCOME) {
                        daySales += tx.amount
                    } else if (tx.typeEnum == TransactionType.EXPENSE) {
                        dayExpense += tx.amount
                    }
                }
            }
            ChartPoint(label = label, primaryValue = daySales, secondaryValue = dayExpense)
        }

        // Last 6 months revenue vs expense & profit trend
        val monthNames = arrayOf("জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
        val monthlyComparison = mutableListOf<ChartPoint>()
        val profitTrend = mutableListOf<ChartPoint>()
        for (offset in 5 downTo 0) {
            val mCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.MONTH, -offset)
            }
            val y = mCal.get(Calendar.YEAR)
            val m = mCal.get(Calendar.MONTH)
            var mRev = 0.0
            var mExp = 0.0
            var mCogs = 0.0
            for (tx in activeTx) {
                txCal.timeInMillis = tx.txDateMillis
                if (txCal.get(Calendar.YEAR) == y && txCal.get(Calendar.MONTH) == m) {
                    when (tx.typeEnum) {
                        TransactionType.SALE -> {
                            mRev += tx.amount
                            mCogs += tx.cogsAmount
                        }
                        TransactionType.INCOME -> mRev += tx.amount
                        TransactionType.EXPENSE -> mExp += tx.amount
                        else -> Unit
                    }
                }
            }
            val label = monthNames[m]
            monthlyComparison += ChartPoint(label = label, primaryValue = mRev, secondaryValue = mExp)
            profitTrend += ChartPoint(label = label, primaryValue = (mRev - mCogs) - mExp)
        }

        // Expense breakdown
        val totalExpForShare = expenseByCategory.values.sum().coerceAtLeast(1.0)
        val expenseBreakdown = expenseByCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, amt) ->
                ExpenseBreakdown(cat, amt, (amt / totalExpForShare) * 100.0)
            }

        // Product performance
        val productPerf = products.map { product ->
            val salesForProduct = activeTx.filter {
                it.typeEnum == TransactionType.SALE &&
                    (it.productId == product.id ||
                        (!it.productName.isNullOrBlank() &&
                            (it.productName.equals(product.nameBn, ignoreCase = true) ||
                                it.productName.equals(product.nameEn.orEmpty(), ignoreCase = true))))
            }
            val qty = salesForProduct.sumOf { it.quantity }
            val rev = salesForProduct.sumOf { it.amount }
            val cogs = salesForProduct.sumOf {
                if (it.cogsAmount > 0) it.cogsAmount else it.quantity * product.purchasePrice
            }
            ProductPerformance(
                product = product,
                unitsSold = qty,
                revenue = rev,
                estimatedProfit = rev - cogs
            )
        }

        val topProducts = productPerf.sortedByDescending { it.estimatedProfit }.take(5)
        val slowProducts = productPerf.sortedBy { it.unitsSold }.take(5)
        val lowStock = products.filter { it.isLowStock }.sortedBy { it.stockQuantity }

        val warnings = mutableListOf<String>()
        if (products.isEmpty()) warnings += "মজুদ পণ্যের তালিকা খালি — COGS এবং লাভের হিসাব সম্পূর্ণ নয়।"
        if (activeTx.any { it.typeEnum == TransactionType.SALE && it.cogsAmount <= 0.0 }) {
            warnings += "কিছু বিক্রিতে ক্রয়মূল্য (COGS) যুক্ত নেই; ফলে মোট লাভ আনুমানিক।"
        }
        if (openingCash == 0.0 && activeTx.none { it.typeEnum == TransactionType.OWNER_DEPOSIT }) {
            warnings += "প্রারম্ভিক নগদ (Opening Cash) ০ টাকা হিসেবে ধরা হয়েছে।"
        }

        return FinancialSummary(
            todaySales = todaySales,
            todayExpenses = todayExpenses,
            todayCashInflow = todayInflow,
            todayCashOutflow = todayOutflow,
            todayNetCashMovement = todayInflow - todayOutflow,
            monthlySales = monthlySales,
            monthlyExpenses = monthlyExpenses,
            monthlyPurchases = monthlyPurchases,
            monthlyNetProfit = monthlyNetProfit,
            yearlyRevenue = yearlyRevenue,
            yearlyCogs = yearlyCogs,
            yearlyGrossProfit = yearlyGrossProfit,
            yearlyOperatingExpenses = yearlyOperatingExpenses,
            yearlyNetProfit = yearlyNetProfit,
            yearlyLosses = yearlyLosses,
            profitMarginPercent = profitMargin,
            openingCash = openingCash,
            currentCashBalance = currentCashBalance,
            totalCashInflows = totalCashInflows,
            totalCashOutflows = totalCashOutflows,
            outstandingCustomerDues = customerDues,
            outstandingSupplierDues = supplierDues,
            outstandingLoans = totalLoans,
            ownerCapitalNet = netCapital,
            openingInventoryValue = openingInventoryValue,
            totalInventoryPurchases = totalPurchases,
            closingInventoryValue = closingInventoryValue,
            dailySalesSeries = dailySeries,
            monthlyComparisonSeries = monthlyComparison,
            profitTrendSeries = profitTrend,
            expenseCategories = expenseBreakdown,
            topProducts = topProducts,
            slowMovingProducts = slowProducts,
            lowStockProducts = lowStock,
            trialBalanceLines = trialBalance,
            completenessWarnings = warnings
        )
    }

    fun computePeriodBreakdown(
        transactions: List<AccountingTransaction>,
        period: TimePeriodFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodFinancialBreakdown {
        val activeTx = transactions.filter { !it.voided }
        val startMillis = computePeriodStartMillis(period, nowMillis)
        val filtered = activeTx.filter { it.txDateMillis in startMillis..nowMillis }

        var revenue = 0.0
        var cogs = 0.0
        var expenses = 0.0
        var purchases = 0.0
        var cashInflow = 0.0
        var cashOutflow = 0.0
        val expenseByCategory = mutableMapOf<String, Double>()

        for (tx in filtered) {
            if (tx.amount.isNaN() || tx.amount <= 0.0) continue
            val paid = tx.paidAmount.takeUnless { it.isNaN() }?.coerceIn(0.0, tx.amount) ?: 0.0
            when (tx.typeEnum) {
                TransactionType.SALE -> {
                    revenue += tx.amount
                    cogs += tx.cogsAmount
                    cashInflow += paid
                }
                TransactionType.INCOME -> {
                    revenue += tx.amount
                    cashInflow += paid
                }
                TransactionType.PURCHASE -> {
                    purchases += tx.amount
                    cashOutflow += paid
                }
                TransactionType.EXPENSE -> {
                    expenses += tx.amount
                    cashOutflow += paid
                    val cat = tx.category?.takeIf { it.isNotBlank() } ?: "সাধারণ খরচ"
                    expenseByCategory[cat] = (expenseByCategory[cat] ?: 0.0) + tx.amount
                }
                TransactionType.CUSTOMER_PAYMENT, TransactionType.LOAN_TAKEN, TransactionType.OWNER_DEPOSIT -> {
                    cashInflow += tx.amount
                }
                TransactionType.SUPPLIER_PAYMENT, TransactionType.LOAN_REPAYMENT, TransactionType.OWNER_WITHDRAWAL -> {
                    cashOutflow += tx.amount
                }
                TransactionType.INVENTORY_ADJUSTMENT -> Unit
            }
        }

        val grossProfit = revenue - cogs
        val netProfit = grossProfit - expenses
        val profitAmount = netProfit.coerceAtLeast(0.0)
        val lossAmount = if (netProfit < 0.0) abs(netProfit) else 0.0
        val marginPercent = if (revenue > 0.0) (netProfit / revenue) * 100.0 else 0.0

        val totalExp = expenseByCategory.values.sum().coerceAtLeast(1.0)
        val expenseBreakdown = expenseByCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, amt) -> ExpenseBreakdown(cat, amt, (amt / totalExp) * 100.0) }

        val series = buildPeriodChartSeries(activeTx, period, nowMillis)

        return PeriodFinancialBreakdown(
            period = period,
            startMillis = startMillis,
            endMillis = nowMillis,
            revenue = revenue,
            cogs = cogs,
            grossProfit = grossProfit,
            expenses = expenses,
            netProfit = netProfit,
            profitAmount = profitAmount,
            lossAmount = lossAmount,
            purchases = purchases,
            cashInflow = cashInflow,
            cashOutflow = cashOutflow,
            profitMarginPercent = marginPercent,
            transactionCount = filtered.size,
            series = series,
            expenseCategories = expenseBreakdown
        )
    }

    private fun computePeriodStartMillis(period: TimePeriodFilter, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        when (period) {
            TimePeriodFilter.Hourly -> {
                return nowMillis - 24L * 60L * 60L * 1000L
            }
            TimePeriodFilter.Daily -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
            TimePeriodFilter.Weekly -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
            TimePeriodFilter.Monthly -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
            is TimePeriodFilter.LastMonths -> {
                val safeMonths = period.months.coerceIn(1, 11)
                cal.add(Calendar.MONTH, -safeMonths)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
            TimePeriodFilter.Yearly -> {
                cal.add(Calendar.YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
        }
    }

    private fun buildPeriodChartSeries(
        activeTx: List<AccountingTransaction>,
        period: TimePeriodFilter,
        nowMillis: Long
    ): List<ChartPoint> {
        val monthNames = arrayOf("জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে")

        return when (period) {
            TimePeriodFilter.Hourly -> {
                val hourEndCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                (23 downTo 0).map { offset ->
                    val bucketStart = hourEndCal.timeInMillis - offset * 3_600_000L
                    val bucketEnd = if (offset == 0) nowMillis else bucketStart + 3_599_999L
                    val c = Calendar.getInstance().apply { timeInMillis = bucketStart }
                    val label = String.format(Locale.US, "%02d:00", c.get(Calendar.HOUR_OF_DAY))
                    aggregateBucket(label, activeTx, bucketStart, bucketEnd)
                }
            }

            TimePeriodFilter.Daily -> {
                (6 downTo 0).map { offset ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        add(Calendar.DAY_OF_YEAR, -offset)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val start = cal.timeInMillis
                    val end = if (offset == 0) nowMillis else start + 86_399_999L
                    val label = String.format(Locale.US, "%02d/%02d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
                    aggregateBucket(label, activeTx, start, end)
                }
            }

            TimePeriodFilter.Weekly -> {
                // Last 4 weeks so weekly trend is clear
                (3 downTo 0).map { weekOffset ->
                    val end = nowMillis - weekOffset * 7L * 86_400_000L
                    val start = end - 7L * 86_400_000L + 1L
                    val label = "W${4 - weekOffset}"
                    aggregateBucket(label, activeTx, start, end)
                }
            }

            TimePeriodFilter.Monthly, is TimePeriodFilter.LastMonths -> {
                val monthsCount = if (period is TimePeriodFilter.LastMonths) period.months.coerceIn(1, 11) else 1
                if (monthsCount == 1) {
                    (3 downTo 0).map { weekOffset ->
                        val end = nowMillis - weekOffset * 7L * 86_400_000L
                        val start = end - 7L * 86_400_000L + 1L
                        val label = "W${4 - weekOffset}"
                        aggregateBucket(label, activeTx, start, end)
                    }
                } else {
                    (monthsCount - 1 downTo 0).map { offset ->
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = nowMillis
                            add(Calendar.MONTH, -offset)
                            set(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val start = cal.timeInMillis
                        val end = if (offset == 0) {
                            nowMillis
                        } else {
                            (cal.clone() as Calendar).apply {
                                add(Calendar.MONTH, 1)
                                add(Calendar.MILLISECOND, -1)
                            }.timeInMillis
                        }
                        val label = monthNames[cal.get(Calendar.MONTH)]
                        aggregateBucket(label, activeTx, start, end)
                    }
                }
            }

            TimePeriodFilter.Yearly -> {
                (11 downTo 0).map { offset ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        add(Calendar.MONTH, -offset)
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val start = cal.timeInMillis
                    val end = if (offset == 0) {
                        nowMillis
                    } else {
                        (cal.clone() as Calendar).apply {
                            add(Calendar.MONTH, 1)
                            add(Calendar.MILLISECOND, -1)
                        }.timeInMillis
                    }
                    val label = monthNames[cal.get(Calendar.MONTH)]
                    aggregateBucket(label, activeTx, start, end)
                }
            }
        }
    }

    private fun aggregateBucket(
        label: String,
        activeTx: List<AccountingTransaction>,
        startMillis: Long,
        endMillis: Long
    ): ChartPoint {
        var rev = 0.0
        var cogs = 0.0
        var exp = 0.0
        for (tx in activeTx) {
            if (tx.txDateMillis in startMillis..endMillis) {
                when (tx.typeEnum) {
                    TransactionType.SALE -> {
                        rev += tx.amount
                        cogs += tx.cogsAmount
                    }
                    TransactionType.INCOME -> rev += tx.amount
                    TransactionType.EXPENSE -> exp += tx.amount
                    else -> Unit
                }
            }
        }
        val net = (rev - cogs) - exp
        return ChartPoint(
            label = label,
            primaryValue = rev,
            secondaryValue = exp,
            tertiaryValue = net
        )
    }
}
