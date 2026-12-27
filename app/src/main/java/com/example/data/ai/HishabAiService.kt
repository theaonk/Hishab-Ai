package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AppLanguage
import com.example.core.formatNumber
import com.example.core.formatTaka
import com.example.domain.AccountingEngine
import com.example.domain.AccountingTransaction
import com.example.domain.BusinessProfile
import com.example.domain.FinancialSummary
import com.example.domain.Party
import com.example.domain.PartyType
import com.example.domain.PaymentMethod
import com.example.domain.Product
import com.example.domain.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.json.JSONObject
import java.util.UUID

private const val TAG = "HishabAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ScannedInventoryItem(
    val nameBn: String,
    val nameEn: String?,
    val unit: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val stockQuantity: Double
)

data class PendingAiTransaction(
    val id: String = UUID.randomUUID().toString(),
    val transaction: AccountingTransaction,
    val matchedProduct: Product?,
    val matchedParty: Party?,
    val summaryBn: String,
    val summaryEn: String
)

data class AiTurnOutcome(
    val replyText: String,
    val recordedTransactions: List<AccountingTransaction> = emptyList(),
    val pendingConfirmations: List<PendingAiTransaction> = emptyList(),
    val updatedHistory: List<Content> = emptyList()
)

interface AiToolExecutionContext {
    val language: AppLanguage
    val business: BusinessProfile?
    val products: List<Product>
    val parties: List<Party>
    val transactions: List<AccountingTransaction>
    val summary: FinancialSummary
    suspend fun saveTransaction(
        tx: AccountingTransaction,
        matchedProduct: Product?,
        matchedParty: Party?
    ): Result<String>
    suspend fun saveProduct(product: Product): Result<String>
}

class HishabAiService {

    private val functionDeclarations: List<FunctionDeclaration> by lazy {
        listOf(
            FunctionDeclaration(
                name = "record_sale",
                description = "Record a product or general sale transaction. If amount is missing or product is ambiguous, ask clarification instead of guessing.",
                parameters = mapOf(
                    "amount" to Schema.double("Total sale amount in Bangladeshi Taka (BDT)"),
                    "productName" to Schema.string("Name of the product sold in Bangla or English", nullable = true),
                    "quantity" to Schema.double("Quantity sold", nullable = true),
                    "unitPrice" to Schema.double("Unit selling price", nullable = true),
                    "customerName" to Schema.string("Customer name if due or named", nullable = true),
                    "paidAmount" to Schema.double("Amount paid immediately in cash/bank/bKash. Defaults to full amount if cash sale.", nullable = true),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD", "DUE"), "Payment method"),
                    "note" to Schema.string("Short transaction description in Bangla", nullable = true),
                    "confirmed" to Schema.boolean("True if user clearly specified amount, type, and item without ambiguity; false if confirmation is needed.")
                ),
                optionalParameters = listOf("productName", "quantity", "unitPrice", "customerName", "paidAmount", "note")
            ),
            FunctionDeclaration(
                name = "record_purchase",
                description = "Record inventory/stock purchase from a supplier. Inventory purchases increase inventory asset, not immediate P&L expense.",
                parameters = mapOf(
                    "amount" to Schema.double("Total purchase cost in BDT"),
                    "productName" to Schema.string("Product purchased", nullable = true),
                    "quantity" to Schema.double("Quantity purchased", nullable = true),
                    "unitPrice" to Schema.double("Unit purchase price", nullable = true),
                    "supplierName" to Schema.string("Supplier name if any", nullable = true),
                    "paidAmount" to Schema.double("Amount paid immediately", nullable = true),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD", "DUE"), "Payment method"),
                    "note" to Schema.string("Short note in Bangla", nullable = true),
                    "confirmed" to Schema.boolean("True if transaction details are unambiguous")
                ),
                optionalParameters = listOf("productName", "quantity", "unitPrice", "supplierName", "paidAmount", "note")
            ),
            FunctionDeclaration(
                name = "record_expense",
                description = "Record an operating business expense (rent, electricity, salary, transport, tea, repairs).",
                parameters = mapOf(
                    "amount" to Schema.double("Expense amount in BDT"),
                    "category" to Schema.string("Expense category in Bangla (e.g., বিদ্যুৎ বিল, দোকান ভাড়া, যাতায়াত, কর্মচারী বেতন)"),
                    "supplierName" to Schema.string("Vendor/payee name if any", nullable = true),
                    "paidAmount" to Schema.double("Amount paid immediately", nullable = true),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD", "DUE"), "Payment method"),
                    "note" to Schema.string("Expense note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("supplierName", "paidAmount", "note")
            ),
            FunctionDeclaration(
                name = "record_income",
                description = "Record non-inventory business income (commission, service charge, scrap sale).",
                parameters = mapOf(
                    "amount" to Schema.double("Income amount in BDT"),
                    "category" to Schema.string("Income category in Bangla"),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD", "DUE"), "Payment method"),
                    "note" to Schema.string("Note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("note")
            ),
            FunctionDeclaration(
                name = "record_customer_payment",
                description = "Record cash/mobile payment received from a customer against their due balance.",
                parameters = mapOf(
                    "amount" to Schema.double("Payment received in BDT"),
                    "customerName" to Schema.string("Customer name"),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD"), "Payment method"),
                    "note" to Schema.string("Note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("note")
            ),
            FunctionDeclaration(
                name = "record_supplier_payment",
                description = "Record payment made to a supplier against payable due balance.",
                parameters = mapOf(
                    "amount" to Schema.double("Amount paid to supplier in BDT"),
                    "supplierName" to Schema.string("Supplier name"),
                    "paymentMethod" to Schema.enumeration(listOf("CASH", "BANK", "BKASH", "NAGAD"), "Payment method"),
                    "note" to Schema.string("Note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("note")
            ),
            FunctionDeclaration(
                name = "record_loan",
                description = "Record a business loan taken or owner cash deposit/withdrawal.",
                parameters = mapOf(
                    "amount" to Schema.double("Amount in BDT"),
                    "entryKind" to Schema.enumeration(listOf("LOAN_TAKEN", "OWNER_DEPOSIT", "OWNER_WITHDRAWAL"), "Type of capital or loan movement"),
                    "partyName" to Schema.string("Lender or person name", nullable = true),
                    "note" to Schema.string("Note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("partyName", "note")
            ),
            FunctionDeclaration(
                name = "record_loan_repayment",
                description = "Record repayment of an existing business loan.",
                parameters = mapOf(
                    "amount" to Schema.double("Repayment amount in BDT"),
                    "lenderName" to Schema.string("Lender name", nullable = true),
                    "note" to Schema.string("Note", nullable = true),
                    "confirmed" to Schema.boolean("True if unambiguous")
                ),
                optionalParameters = listOf("lenderName", "note")
            ),
            FunctionDeclaration(
                name = "update_inventory",
                description = "Add a new product or update stock quantity and prices of an existing product.",
                parameters = mapOf(
                    "productName" to Schema.string("Product name in Bangla"),
                    "stockQuantity" to Schema.double("Available stock quantity"),
                    "purchasePrice" to Schema.double("Purchase price per unit in BDT"),
                    "sellingPrice" to Schema.double("Selling price per unit in BDT"),
                    "unit" to Schema.string("Unit e.g., কেজি, লিটার, পিস", nullable = true),
                    "lowStockThreshold" to Schema.double("Low stock alert threshold", nullable = true)
                ),
                optionalParameters = listOf("unit", "lowStockThreshold")
            ),
            FunctionDeclaration(
                name = "get_daily_summary",
                description = "Get deterministic today's sales, expenses, cash inflow/outflow, and net cash movement from database.",
                parameters = mapOf(
                    "dateOffsetDays" to Schema.integer("0 for today, 1 for yesterday")
                ),
                optionalParameters = listOf("dateOffsetDays")
            ),
            FunctionDeclaration(
                name = "get_monthly_summary",
                description = "Get deterministic current month sales, purchases, operating expenses, and net profit.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "get_yearly_summary",
                description = "Get deterministic annual revenue, COGS, gross profit, operating expenses, net profit, inventory, and dues.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "calculate_profit",
                description = "Calculate deterministic revenue, COGS, gross profit, net profit, losses, and expenses for hourly (24h), daily, weekly, monthly, last 1-11 months, or yearly periods.",
                parameters = mapOf(
                    "period" to Schema.enumeration(listOf("hourly", "daily", "weekly", "monthly", "last_n_months", "yearly"), "Period granularity"),
                    "months" to Schema.integer("If period is last_n_months, number of months between 1 and 11", nullable = true)
                ),
                optionalParameters = listOf("months")
            ),
            FunctionDeclaration(
                name = "get_cash_balance",
                description = "Get current cash balance = opening cash + cash inflows - cash outflows.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "get_customer_dues",
                description = "Get outstanding customer receivables (baki) either for a specific customer or all customers.",
                parameters = mapOf(
                    "customerName" to Schema.string("Optional customer name to filter", nullable = true)
                ),
                optionalParameters = listOf("customerName")
            ),
            FunctionDeclaration(
                name = "get_supplier_dues",
                description = "Get outstanding supplier payables and total supplier payments.",
                parameters = mapOf(
                    "supplierName" to Schema.string("Optional supplier name to filter", nullable = true)
                ),
                optionalParameters = listOf("supplierName")
            ),
            FunctionDeclaration(
                name = "generate_financial_report",
                description = "Fetch complete verified business metrics, top products, slow products, expense categories, and completeness warnings for AI financial report or advice.",
                parameters = mapOf(
                    "period" to Schema.enumeration(listOf("month", "year"), "Report period")
                )
            )
        )
    }

    private fun buildSystemInstruction(language: AppLanguage, business: BusinessProfile?): Content {
        val bizName = business?.businessName ?: "ব্যবসা"
        val langPref = if (language == AppLanguage.BN) "Bangla (বাংলা)" else "English"
        return content {
            text(
                """
                You are Hishab AI (হিসাব AI), an expert Bangladeshi SME accountant and friendly business advisor for "$bizName".
                Primary response language: $langPref (switch naturally if the user speaks/types in English or mixed Banglish).
                Currency: Bangladeshi Taka (৳). Convert numbers naturally in Bangla responses.

                CRITICAL RULES:
                1. ALWAYS use the provided tools/functions to read database records, calculate profit, check dues, or record transactions. NEVER invent numbers or calculate totals from memory.
                2. NEVER save an ambiguous financial transaction without asking clarification first. If amount, transaction type, product (when selling/buying stock), or customer/supplier (for due/payment) is unclear or missing, ask a short polite question in Bangla and set confirmed=false or don't call the write tool yet.
                3. When the user gives a clear, complete transaction (e.g., "আজকে আমি ১ লিটার তেল ১৮০ টাকায় বিক্রি করেছি" or "আজকে ৫০০ টাকার চাল কিনেছি"), call the appropriate tool with confirmed=true, then confirm clearly in Bangla what was recorded.
                4. Distinguish verified facts from estimates/suggestions, and mention any incomplete data warnings returned by generate_financial_report.
                5. Keep spoken-friendly replies concise, warm, and easy for a non-technical shop owner to understand.
                """.trimIndent()
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun createAccountantModel(
        modelName: String,
        level: ThinkingLevel,
        language: AppLanguage,
        business: BusinessProfile?
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = listOf(Tool.functionDeclarations(functionDeclarations)),
        systemInstruction = buildSystemInstruction(language, business)
    )

    private val primaryReportModel by lazy {
        // High thinking mode without maxOutputTokens cap for complex Year-End Reports & Advisor
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private val fallbackReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val searchGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    private val scannerSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "nameBn" to Schema.string("Product name in Bangla (translate or keep Bengali script)"),
                        "nameEn" to Schema.string("Product name in English if present", nullable = true),
                        "unit" to Schema.string("Unit such as কেজি, লিটার, পিস, প্যাকেট"),
                        "purchasePrice" to Schema.double("Purchase/cost price per unit in BDT (0 if unknown)"),
                        "sellingPrice" to Schema.double("Selling/MRP price per unit in BDT (0 if unknown)"),
                        "stockQuantity" to Schema.double("Stock quantity if listed (default 10 if absent)")
                    ),
                    optionalProperties = listOf("nameEn")
                ),
                description = "Extracted inventory items from the price list, invoice, or spreadsheet"
            )
        )
    )

    private fun scannerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scannerSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scannerConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackScannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scannerConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val audioTranscribePrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val audioTranscribeFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    /**
     * Multi-turn conversational AI Accountant with deterministic function calling loop.
     */
    suspend fun sendAccountantTurn(
        userMessage: String,
        history: List<Content>,
        ctx: AiToolExecutionContext
    ): AiTurnOutcome {
        val primary = createAccountantModel("gemini-4-hydrogen", ThinkingLevel.LOW, ctx.language, ctx.business)
        val fallback = createAccountantModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, ctx.language, ctx.business)

        val recorded = mutableListOf<AccountingTransaction>()
        val pendingConfirmations = mutableListOf<PendingAiTransaction>()

        val chatHistory = history.toMutableList()
        val finalReply = runWithFallback(primary, fallback) { model ->
            recorded.clear()
            pendingConfirmations.clear()
            val chat = model.startChat(history = chatHistory.toList())
            var response = chat.sendMessage(userMessage)
            var hops = 0
            while (response.functionCalls.isNotEmpty() && hops < 5) {
                hops++
                val toolResponses = mutableListOf<FunctionResponsePart>()
                for (call in response.functionCalls) {
                    val resultJson = executeFunctionCall(call, ctx, recorded, pendingConfirmations)
                    toolResponses += FunctionResponsePart(
                        name = call.name,
                        response = resultJson,
                        id = call.id
                    )
                }
                // Gemini API only accepts "user" and "model" roles; function responses must use role = "user".
                val functionContent = Content(role = "user", parts = toolResponses)
                response = chat.sendMessage(functionContent)
            }
            response.text.orEmpty()
        }

        val updatedHistory = history.toMutableList().apply {
            add(content("user") { text(userMessage) })
            if (finalReply.isNotBlank()) {
                add(content("model") { text(finalReply) })
            }
        }

        return AiTurnOutcome(
            replyText = finalReply.ifBlank {
                if (ctx.language == AppLanguage.BN) "দুঃখিত, আমি এই মুহূর্তে উত্তর তৈরি করতে পারিনি।"
                else "Sorry, I could not generate a response right now."
            },
            recordedTransactions = recorded,
            pendingConfirmations = pendingConfirmations,
            updatedHistory = updatedHistory
        )
    }

    private suspend fun executeFunctionCall(
        call: FunctionCallPart,
        ctx: AiToolExecutionContext,
        recorded: MutableList<AccountingTransaction>,
        pendingConfirmations: MutableList<PendingAiTransaction>
    ): JsonObject {
        val args = call.args
        val bizId = ctx.business?.id.orEmpty()

        return when (call.name) {
            "record_sale", "record_purchase", "record_expense", "record_income",
            "record_customer_payment", "record_supplier_payment", "record_loan", "record_loan_repayment" -> {
                handleRecordTool(call.name, args, bizId, ctx, recorded, pendingConfirmations)
            }

            "update_inventory" -> {
                val name = args.str("productName").orEmpty().trim()
                val stock = args.double("stockQuantity") ?: 0.0
                val buy = args.double("purchasePrice") ?: 0.0
                val sell = args.double("sellingPrice") ?: 0.0
                val unit = args.str("unit")?.ifBlank { "পিস" } ?: "পিস"
                val threshold = args.double("lowStockThreshold") ?: 5.0
                if (name.isBlank()) {
                    return buildJsonObject {
                        put("status", "needs_clarification")
                        put("message", "Product name is missing. Ask the user for the product name.")
                    }
                }
                val existing = findMatchingProduct(name, ctx.products)
                val productToSave = (existing ?: Product(nameBn = name)).copy(
                    businessId = bizId,
                    nameBn = name,
                    unit = unit,
                    purchasePrice = if (buy > 0) buy else existing?.purchasePrice ?: 0.0,
                    sellingPrice = if (sell > 0) sell else existing?.sellingPrice ?: 0.0,
                    stockQuantity = stock.coerceAtLeast(0.0),
                    lowStockThreshold = threshold.coerceAtLeast(0.0),
                    openingStock = existing?.openingStock ?: stock.coerceAtLeast(0.0)
                )
                val res = ctx.saveProduct(productToSave)
                if (res.isSuccess) {
                    buildJsonObject {
                        put("status", "saved")
                        put("productName", productToSave.nameBn)
                        put("stockQuantity", productToSave.stockQuantity)
                        put("purchasePrice", productToSave.purchasePrice)
                        put("sellingPrice", productToSave.sellingPrice)
                    }
                } else {
                    buildJsonObject {
                        put("status", "error")
                        put("message", res.exceptionOrNull()?.message ?: "Failed to update product")
                    }
                }
            }

            "get_daily_summary" -> {
                val s = ctx.summary
                buildJsonObject {
                    put("todaySales", s.todaySales)
                    put("todayExpenses", s.todayExpenses)
                    put("todayCashInflow", s.todayCashInflow)
                    put("todayCashOutflow", s.todayCashOutflow)
                    put("todayNetCashMovement", s.todayNetCashMovement)
                    put("currentCashBalance", s.currentCashBalance)
                }
            }

            "get_monthly_summary" -> {
                val s = ctx.summary
                buildJsonObject {
                    put("monthlySales", s.monthlySales)
                    put("monthlyPurchases", s.monthlyPurchases)
                    put("monthlyExpenses", s.monthlyExpenses)
                    put("monthlyNetProfit", s.monthlyNetProfit)
                    put("currentCashBalance", s.currentCashBalance)
                }
            }

            "get_yearly_summary", "generate_financial_report" -> {
                val s = ctx.summary
                buildJsonObject {
                    put("yearlyRevenue", s.yearlyRevenue)
                    put("yearlyCogs", s.yearlyCogs)
                    put("yearlyGrossProfit", s.yearlyGrossProfit)
                    put("yearlyOperatingExpenses", s.yearlyOperatingExpenses)
                    put("yearlyNetProfit", s.yearlyNetProfit)
                    put("yearlyLosses", s.yearlyLosses)
                    put("profitMarginPercent", s.profitMarginPercent)
                    put("openingCash", s.openingCash)
                    put("currentCashBalance", s.currentCashBalance)
                    put("openingInventoryValue", s.openingInventoryValue)
                    put("totalInventoryPurchases", s.totalInventoryPurchases)
                    put("closingInventoryValue", s.closingInventoryValue)
                    put("outstandingCustomerDues", s.outstandingCustomerDues)
                    put("outstandingSupplierDues", s.outstandingSupplierDues)
                    put("topProducts", buildJsonArray {
                        s.topProducts.forEach { p ->
                            add(buildJsonObject {
                                put("name", p.product.nameBn)
                                put("unitsSold", p.unitsSold)
                                put("revenue", p.revenue)
                                put("profit", p.estimatedProfit)
                            })
                        }
                    })
                    put("slowMovingProducts", buildJsonArray {
                        s.slowMovingProducts.forEach { p ->
                            add(buildJsonObject {
                                put("name", p.product.nameBn)
                                put("unitsSold", p.unitsSold)
                                put("stock", p.product.stockQuantity)
                            })
                        }
                    })
                    put("lowStockAlerts", buildJsonArray {
                        s.lowStockProducts.forEach { p ->
                            add(buildJsonObject {
                                put("name", p.nameBn)
                                put("stock", p.stockQuantity)
                                put("unit", p.unit)
                            })
                        }
                    })
                    put("expenseCategories", buildJsonArray {
                        s.expenseCategories.forEach { e ->
                            add(buildJsonObject {
                                put("category", e.category)
                                put("amount", e.amount)
                                put("sharePercent", e.sharePercent)
                            })
                        }
                    })
                    put("completenessWarnings", buildJsonArray {
                        s.completenessWarnings.forEach { add(JsonPrimitive(it)) }
                    })
                }
            }

            "calculate_profit" -> {
                val periodKey = args.str("period")?.lowercase() ?: "monthly"
                val monthsArg = (args.double("months")?.toInt() ?: 1).coerceIn(1, 11)
                val filter = when (periodKey) {
                    "hourly" -> com.example.domain.TimePeriodFilter.Hourly
                    "daily", "today" -> com.example.domain.TimePeriodFilter.Daily
                    "weekly" -> com.example.domain.TimePeriodFilter.Weekly
                    "last_n_months" -> com.example.domain.TimePeriodFilter.LastMonths(monthsArg)
                    "yearly", "year" -> com.example.domain.TimePeriodFilter.Yearly
                    else -> com.example.domain.TimePeriodFilter.Monthly
                }
                val b = AccountingEngine.computePeriodBreakdown(ctx.transactions, filter)
                buildJsonObject {
                    put("period", filter.label(ctx.language))
                    put("revenue", b.revenue)
                    put("cogs", b.cogs)
                    put("grossProfit", b.grossProfit)
                    put("operatingExpenses", b.expenses)
                    put("netProfit", b.netProfit)
                    put("profitAmount", b.profitAmount)
                    put("lossAmount", b.lossAmount)
                    put("purchases", b.purchases)
                    put("cashInflow", b.cashInflow)
                    put("cashOutflow", b.cashOutflow)
                    put("profitMarginPercent", b.profitMarginPercent)
                }
            }

            "get_cash_balance" -> buildJsonObject {
                put("openingCash", ctx.summary.openingCash)
                put("totalCashInflows", ctx.summary.totalCashInflows)
                put("totalCashOutflows", ctx.summary.totalCashOutflows)
                put("currentCashBalance", ctx.summary.currentCashBalance)
            }

            "get_customer_dues" -> {
                val filter = args.str("customerName")?.trim()
                val customers = ctx.parties.filter { it.typeEnum == PartyType.CUSTOMER }
                    .filter { filter.isNullOrBlank() || it.name.contains(filter, ignoreCase = true) }
                buildJsonObject {
                    put("totalCustomerDues", customers.sumOf { it.balanceDue })
                    put("customers", buildJsonArray {
                        customers.forEach { c ->
                            add(buildJsonObject {
                                put("name", c.name)
                                put("balanceDue", c.balanceDue)
                                put("totalVolume", c.totalVolume)
                            })
                        }
                    })
                }
            }

            "get_supplier_dues" -> {
                val filter = args.str("supplierName")?.trim()
                val suppliers = ctx.parties.filter { it.typeEnum == PartyType.SUPPLIER }
                    .filter { filter.isNullOrBlank() || it.name.contains(filter, ignoreCase = true) }
                val supplierPayments = ctx.transactions.filter {
                    !it.voided && it.typeEnum == TransactionType.SUPPLIER_PAYMENT &&
                        (filter.isNullOrBlank() || it.partyName.orEmpty().contains(filter, ignoreCase = true))
                }
                buildJsonObject {
                    put("totalSupplierDues", suppliers.sumOf { it.balanceDue })
                    put("totalPaidToSuppliers", supplierPayments.sumOf { it.amount })
                    put("suppliers", buildJsonArray {
                        suppliers.forEach { s ->
                            add(buildJsonObject {
                                put("name", s.name)
                                put("balanceDue", s.balanceDue)
                                put("totalVolume", s.totalVolume)
                            })
                        }
                    })
                }
            }

            else -> buildJsonObject {
                put("status", "error")
                put("message", "Unknown tool ${call.name}")
            }
        }
    }

    private suspend fun handleRecordTool(
        toolName: String,
        args: Map<String, JsonElement>,
        bizId: String,
        ctx: AiToolExecutionContext,
        recorded: MutableList<AccountingTransaction>,
        pendingConfirmations: MutableList<PendingAiTransaction>
    ): JsonObject {
        val amount = args.double("amount") ?: 0.0
        if (amount <= 0.0) {
            return buildJsonObject {
                put("status", "needs_clarification")
                put("message", "Amount is missing or zero. Ask the user for the exact Taka amount.")
            }
        }

        val txType = when (toolName) {
            "record_sale" -> TransactionType.SALE
            "record_purchase" -> TransactionType.PURCHASE
            "record_expense" -> TransactionType.EXPENSE
            "record_income" -> TransactionType.INCOME
            "record_customer_payment" -> TransactionType.CUSTOMER_PAYMENT
            "record_supplier_payment" -> TransactionType.SUPPLIER_PAYMENT
            "record_loan" -> TransactionType.safeParse(args.str("entryKind") ?: "LOAN_TAKEN")
            "record_loan_repayment" -> TransactionType.LOAN_REPAYMENT
            else -> TransactionType.EXPENSE
        }

        val productName = args.str("productName")?.trim()?.takeIf { it.isNotBlank() }
        val partyName = (args.str("customerName") ?: args.str("supplierName")
            ?: args.str("partyName") ?: args.str("lenderName"))?.trim()?.takeIf { it.isNotBlank() }
        val quantity = (args.double("quantity") ?: 0.0).coerceAtLeast(0.0)
        val unitPrice = args.double("unitPrice") ?: if (quantity > 0) amount / quantity else amount
        val method = PaymentMethod.safeParse(args.str("paymentMethod") ?: "CASH")
        val paidAmount = when {
            args.double("paidAmount") != null -> args.double("paidAmount")!!.coerceIn(0.0, amount)
            method == PaymentMethod.DUE -> 0.0
            else -> amount
        }
        val dueAmount = (amount - paidAmount).coerceAtLeast(0.0)
        val category = args.str("category")?.trim()?.takeIf { it.isNotBlank() }
        val note = args.str("note")?.trim()?.takeIf { it.isNotBlank() }
        val confirmed = args.bool("confirmed") ?: false

        val matchedProduct = productName?.let { findMatchingProduct(it, ctx.products) }
        val matchedParty = partyName?.let { findMatchingParty(it, ctx.parties) }

        val cogs = if (txType == TransactionType.SALE && matchedProduct != null) {
            val effQty = if (quantity > 0) quantity else 1.0
            effQty * matchedProduct.purchasePrice
        } else 0.0

        val tx = AccountingTransaction(
            businessId = bizId,
            clientTxId = UUID.randomUUID().toString(),
            txType = txType.name,
            amount = amount,
            cogsAmount = cogs,
            quantity = quantity,
            unitPrice = unitPrice,
            paidAmount = paidAmount,
            dueAmount = dueAmount,
            paymentMethod = method.name,
            txDateMillis = System.currentTimeMillis(),
            productId = matchedProduct?.id,
            productName = matchedProduct?.nameBn ?: productName,
            partyId = matchedParty?.id,
            partyName = matchedParty?.name ?: partyName,
            category = category,
            note = note ?: productName ?: category ?: txType.labelBn
        )

        // Check duplicate protection
        if (AccountingEngine.isDuplicateCandidate(tx, ctx.transactions)) {
            pendingConfirmations += PendingAiTransaction(
                transaction = tx,
                matchedProduct = matchedProduct,
                matchedParty = matchedParty,
                summaryBn = "সম্ভাব্য ডুপ্লিকেট: ${tx.typeEnum.labelBn} ${formatTaka(tx.amount, AppLanguage.BN)} (${tx.productName ?: tx.category ?: ""})",
                summaryEn = "Possible duplicate: ${tx.typeEnum.labelEn} ${formatTaka(tx.amount, AppLanguage.EN)}"
            )
            return buildJsonObject {
                put("status", "pending_confirmation")
                put("reason", "A very similar transaction was just recorded. Ask user to confirm via the card.")
            }
        }

        if (!confirmed) {
            pendingConfirmations += PendingAiTransaction(
                transaction = tx,
                matchedProduct = matchedProduct,
                matchedParty = matchedParty,
                summaryBn = "${tx.typeEnum.labelBn}: ${tx.productName ?: tx.category ?: tx.partyName ?: ""} — ${formatTaka(tx.amount, AppLanguage.BN)}",
                summaryEn = "${tx.typeEnum.labelEn}: ${tx.productName ?: tx.category ?: tx.partyName ?: ""} — ${formatTaka(tx.amount, AppLanguage.EN)}"
            )
            return buildJsonObject {
                put("status", "pending_confirmation")
                put("message", "Confirmation card shown to user.")
            }
        }

        val saveResult = ctx.saveTransaction(tx, matchedProduct, matchedParty)
        return if (saveResult.isSuccess) {
            val savedTx = tx.copy(id = saveResult.getOrDefault(""))
            recorded += savedTx
            buildJsonObject {
                put("status", "saved")
                put("transactionId", savedTx.id)
                put("txType", savedTx.txType)
                put("amount", savedTx.amount)
                put("paidAmount", savedTx.paidAmount)
                put("dueAmount", savedTx.dueAmount)
                savedTx.productName?.let { put("productName", it) }
                savedTx.partyName?.let { put("partyName", it) }
            }
        } else {
            buildJsonObject {
                put("status", "error")
                put("message", saveResult.exceptionOrNull()?.message ?: "Failed to save transaction")
            }
        }
    }

    /**
     * Generates a comprehensive Year-End Financial Report or Business Advisor analysis using ThinkingLevel.HIGH.
     */
    suspend fun generateYearEndReportOrAdvice(
        userQuestion: String,
        summary: FinancialSummary,
        business: BusinessProfile?,
        language: AppLanguage
    ): String {
        val dataSnapshot = buildString {
            appendLine("Business: ${business?.businessName ?: "N/A"} (${business?.category ?: "General"})")
            appendLine("Yearly Revenue: ${formatTaka(summary.yearlyRevenue, AppLanguage.EN)}")
            appendLine("Cost of Goods Sold (COGS): ${formatTaka(summary.yearlyCogs, AppLanguage.EN)}")
            appendLine("Gross Profit: ${formatTaka(summary.yearlyGrossProfit, AppLanguage.EN)}")
            appendLine("Operating Expenses: ${formatTaka(summary.yearlyOperatingExpenses, AppLanguage.EN)}")
            appendLine("Net Profit: ${formatTaka(summary.yearlyNetProfit, AppLanguage.EN)}")
            appendLine("Total Losses: ${formatTaka(summary.yearlyLosses, AppLanguage.EN)}")
            appendLine("Profit Margin: ${String.format("%.1f%%", summary.profitMarginPercent)}")
            appendLine("Opening Cash: ${formatTaka(summary.openingCash, AppLanguage.EN)}, Current Cash Balance: ${formatTaka(summary.currentCashBalance, AppLanguage.EN)}")
            appendLine("Opening Inventory Value: ${formatTaka(summary.openingInventoryValue, AppLanguage.EN)}, Purchases: ${formatTaka(summary.totalInventoryPurchases, AppLanguage.EN)}, Closing Inventory: ${formatTaka(summary.closingInventoryValue, AppLanguage.EN)}")
            appendLine("Customer Receivables (Baki): ${formatTaka(summary.outstandingCustomerDues, AppLanguage.EN)}")
            appendLine("Supplier Payables: ${formatTaka(summary.outstandingSupplierDues, AppLanguage.EN)}")
            appendLine("Top Products: ${summary.topProducts.joinToString { "${it.product.nameBn} (Sold: ${it.unitsSold}, Profit: ${it.estimatedProfit})" }}")
            appendLine("Slow Products: ${summary.slowMovingProducts.joinToString { "${it.product.nameBn} (Sold: ${it.unitsSold}, Stock: ${it.product.stockQuantity})" }}")
            appendLine("Low Stock Alerts: ${summary.lowStockProducts.joinToString { "${it.nameBn} (${it.stockQuantity} ${it.unit})" }}")
            appendLine("Expense Categories: ${summary.expenseCategories.joinToString { "${it.category}: ${it.amount}" }}")
            appendLine("Monthly Comparisons: ${summary.monthlyComparisonSeries.joinToString { "${it.label}: Rev=${it.primaryValue}, Exp=${it.secondaryValue}" }}")
            if (summary.completenessWarnings.isNotEmpty()) {
                appendLine("Data Completeness Warnings: ${summary.completenessWarnings.joinToString(" | ")}")
            }
        }

        val langInstr = if (language == AppLanguage.BN) {
            "Explain clearly in simple, friendly Bangla (বাংলা) for a Bangladeshi shop owner, using Bangladeshi Taka (৳)."
        } else {
            "Explain clearly in plain English with Bangladeshi Taka (৳)."
        }

        val prompt = """
            $langInstr
            Analyze ONLY the verified business accounting data below to answer the owner's request.
            NEVER invent causes or fabricate figures. Clearly separate verified FACTS from ESTIMATES/RECOMMENDATIONS, and explicitly mention any data completeness warnings if records are incomplete.

            Owner request: $userQuestion

            VERIFIED ACCOUNTING DATA:
            $dataSnapshot
        """.trimIndent()

        return runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString().trim()
        }
    }

    /**
     * Search-grounded helper for external Bangladesh market/VAT/business regulations queries.
     */
    suspend fun askMarketGroundedQuery(query: String, language: AppLanguage): String {
        val langInstr = if (language == AppLanguage.BN) "Answer concisely in Bangla." else "Answer concisely in English."
        return withTimeout(30_000L) {
            val response = searchGroundedModel.generateContent("$langInstr\n$query")
            response.text.orEmpty().trim()
        }
    }

    /**
     * Multimodal scanner: extracts inventory items from camera/gallery Bitmap OR spreadsheet/PDF bytes.
     */
    suspend fun extractInventoryFromBitmap(bitmap: Bitmap): List<ScannedInventoryItem> {
        val prompt = content {
            image(bitmap)
            text(
                "Extract every product, price list row, or invoice item from this image. " +
                    "Provide Bangla product name (nameBn), English name if visible, unit (e.g. কেজি, লিটার, পিস), purchasePrice, sellingPrice, and stockQuantity. " +
                    "If only one price is shown, use it as sellingPrice and set purchasePrice to 0."
            )
        }
        return parseScannedItems(prompt)
    }

    suspend fun extractInventoryFromDocumentBytes(
        bytes: ByteArray,
        mimeType: String,
        textPreview: String? = null
    ): List<ScannedInventoryItem> {
        val prompt = content {
            if (!textPreview.isNullOrBlank()) {
                text(
                    "Extract all inventory products from this spreadsheet/price list data:\n\n$textPreview"
                )
            } else {
                inlineData(bytes, mimeType)
                text(
                    "Extract every product from this document/price list. Include nameBn, nameEn, unit, purchasePrice, sellingPrice, and stockQuantity."
                )
            }
        }
        return parseScannedItems(prompt)
    }

    private suspend fun parseScannedItems(prompt: Content): List<ScannedInventoryItem> {
        val jsonStr = runWithFallback(primaryScannerModel, fallbackScannerModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonStr.isBlank()) return emptyList()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val nameBn = obj.optString("nameBn").trim()
            if (nameBn.isBlank()) return@mapNotNull null
            ScannedInventoryItem(
                nameBn = nameBn,
                nameEn = obj.optString("nameEn").takeIf { it.isNotBlank() && it != "null" },
                unit = obj.optString("unit", "পিস").ifBlank { "পিস" },
                purchasePrice = obj.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                sellingPrice = obj.optDouble("sellingPrice", 0.0).coerceAtLeast(0.0),
                stockQuantity = obj.optDouble("stockQuantity", 10.0).coerceAtLeast(0.0)
            )
        }
    }

    /**
     * Transcribes uploaded/recorded Bangla or English audio clip via Firebase AI multimodal audio.
     */
    suspend fun transcribeAudioClip(audioBytes: ByteArray, mimeType: String): String {
        val prompt = content {
            inlineData(audioBytes, mimeType)
            text("Transcribe this audio accurately in its original language (Bangla or mixed Bangla-English). Return only the transcript text.")
        }
        return runWithFallback(audioTranscribePrimary, audioTranscribeFallback) { model ->
            model.generateContent(prompt).text.orEmpty().trim()
        }
    }

    private fun findMatchingProduct(query: String, products: List<Product>): Product? {
        val q = query.trim().lowercase()
        return products.firstOrNull {
            it.nameBn.lowercase() == q || it.nameEn.orEmpty().lowercase() == q
        } ?: products.firstOrNull {
            it.nameBn.lowercase().contains(q) || q.contains(it.nameBn.lowercase()) ||
                (!it.nameEn.isNullOrBlank() && (it.nameEn.lowercase().contains(q) || q.contains(it.nameEn.lowercase())))
        }
    }

    private fun findMatchingParty(query: String, parties: List<Party>): Party? {
        val q = query.trim().lowercase()
        return parties.firstOrNull { it.name.lowercase() == q }
            ?: parties.firstOrNull { it.name.lowercase().contains(q) || q.contains(it.name.lowercase()) }
    }

    private fun Map<String, JsonElement>.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun Map<String, JsonElement>.double(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun Map<String, JsonElement>.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull
}
