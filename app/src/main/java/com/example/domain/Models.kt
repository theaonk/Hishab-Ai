package com.example.domain

import androidx.annotation.Keep
import com.example.core.AppLanguage
import com.example.core.bi
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class TransactionType(val labelBn: String, val labelEn: String) {
    SALE("বিক্রি", "Sale"),
    PURCHASE("পণ্য ক্রয়", "Purchase"),
    EXPENSE("খরচ", "Expense"),
    INCOME("অন্যান্য আয়", "Other Income"),
    CUSTOMER_PAYMENT("বাকি আদায়", "Customer Payment"),
    SUPPLIER_PAYMENT("সাপ্লায়ার পরিশোধ", "Supplier Payment"),
    LOAN_TAKEN("ঋণ গ্রহণ", "Loan Taken"),
    LOAN_REPAYMENT("ঋণ পরিশোধ", "Loan Repayment"),
    OWNER_DEPOSIT("মূলধন জমা", "Owner Deposit"),
    OWNER_WITHDRAWAL("মালিকের উত্তোলন", "Owner Withdrawal"),
    INVENTORY_ADJUSTMENT("স্টক সমন্বয়", "Inventory Adjustment");

    fun label(lang: AppLanguage): String = bi(labelBn, labelEn, lang)

    companion object {
        fun safeParse(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
    }
}

enum class PaymentMethod(val labelBn: String, val labelEn: String) {
    CASH("নগদ", "Cash"),
    BANK("ব্যাংক", "Bank"),
    BKASH("বিকাশ", "bKash"),
    NAGAD("নগদ অ্যাপ", "Nagad"),
    DUE("বাকি", "Due");

    fun label(lang: AppLanguage): String = bi(labelBn, labelEn, lang)

    companion object {
        fun safeParse(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class PartyType(val labelBn: String, val labelEn: String) {
    CUSTOMER("ক্রেতা", "Customer"),
    SUPPLIER("সাপ্লায়ার", "Supplier");

    fun label(lang: AppLanguage): String = bi(labelBn, labelEn, lang)

    companion object {
        fun safeParse(raw: String?): PartyType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class AuditAction(val labelBn: String, val labelEn: String) {
    CREATE("তৈরি", "Created"),
    UPDATE("সংশোধন", "Updated"),
    DELETE("মুছে ফেলা", "Deleted"),
    VOID("বাতিল", "Voided");

    companion object {
        fun safeParse(raw: String?): AuditAction =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CREATE
    }
}

enum class SyncState(val labelBn: String, val labelEn: String) {
    SYNCED("সিঙ্কড", "Synced"),
    PENDING_SYNC("অফলাইন পেন্ডিং", "Pending Sync"),
    CONFLICT("কনফ্লিক্ট", "Sync Conflict"),
    DEMO("ডেমো মোড", "Demo Mode")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phoneNumber: String? = null,
    val email: String? = null,
    val preferredLanguage: String = "bn",
    val activeBusinessId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name.take(100),
        "phoneNumber" to phoneNumber?.take(30)?.takeIf { it.isNotBlank() },
        "email" to email?.take(120)?.takeIf { it.isNotBlank() },
        "preferredLanguage" to if (preferredLanguage == "en") "en" else "bn",
        "activeBusinessId" to activeBusinessId?.take(128)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val category: String = "Grocery",
    val address: String? = null,
    val phoneNumber: String? = null,
    val preferredLanguage: String = "bn",
    val openingCash: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessName" to businessName.take(120),
        "category" to category.take(80),
        "address" to address?.take(200)?.takeIf { it.isNotBlank() },
        "phoneNumber" to phoneNumber?.take(30)?.takeIf { it.isNotBlank() },
        "preferredLanguage" to if (preferredLanguage == "en") "en" else "bn",
        "openingCash" to openingCash.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val nameBn: String = "",
    val nameEn: String? = null,
    val sku: String? = null,
    val unit: String = "পিস",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stockQuantity: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val openingStock: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val unitMargin: Double get() = sellingPrice - purchasePrice
    val marginPercent: Double get() = if (sellingPrice > 0) ((sellingPrice - purchasePrice) / sellingPrice) * 100.0 else 0.0
    val isLowStock: Boolean get() = stockQuantity <= lowStockThreshold

    fun displayName(lang: AppLanguage): String =
        if (lang == AppLanguage.EN && !nameEn.isNullOrBlank()) nameEn else nameBn

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessId" to businessId,
        "nameBn" to nameBn.take(120),
        "nameEn" to nameEn?.take(120)?.takeIf { it.isNotBlank() },
        "sku" to sku?.take(60)?.takeIf { it.isNotBlank() },
        "unit" to unit.ifBlank { "পিস" }.take(30),
        "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
        "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
        "stockQuantity" to stockQuantity.coerceAtLeast(0.0),
        "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0.0),
        "openingStock" to openingStock.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Party(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val phone: String? = null,
    val partyType: String = PartyType.CUSTOMER.name,
    val balanceDue: Double = 0.0,
    val totalVolume: Double = 0.0,
    val notes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val typeEnum: PartyType get() = PartyType.safeParse(partyType)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessId" to businessId,
        "name" to name.take(120),
        "phone" to phone?.take(30)?.takeIf { it.isNotBlank() },
        "partyType" to typeEnum.name,
        "balanceDue" to balanceDue.coerceAtLeast(0.0),
        "totalVolume" to totalVolume.coerceAtLeast(0.0),
        "notes" to notes?.take(300)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AccountingTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val clientTxId: String = "",
    val txType: String = TransactionType.SALE.name,
    val amount: Double = 0.0,
    val cogsAmount: Double = 0.0,
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val txDateMillis: Long = System.currentTimeMillis(),
    val voided: Boolean = false,
    val productId: String? = null,
    val productName: String? = null,
    val partyId: String? = null,
    val partyName: String? = null,
    val category: String? = null,
    val note: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    // Client-only sync metadata (ignored by Firestore when serialized via toCreateMap)
    val pendingSync: Boolean = false,
    val hasConflict: Boolean = false
) {
    val typeEnum: TransactionType get() = TransactionType.safeParse(txType)
    val paymentEnum: PaymentMethod get() = PaymentMethod.safeParse(paymentMethod)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessId" to businessId,
        "clientTxId" to clientTxId.take(128),
        "txType" to typeEnum.name,
        "amount" to amount.coerceAtLeast(0.01),
        "cogsAmount" to cogsAmount.coerceAtLeast(0.0),
        "quantity" to quantity.coerceAtLeast(0.0),
        "unitPrice" to unitPrice.coerceAtLeast(0.0),
        "paidAmount" to paidAmount.coerceAtLeast(0.0),
        "dueAmount" to dueAmount.coerceAtLeast(0.0),
        "paymentMethod" to paymentEnum.name,
        "txDateMillis" to txDateMillis.coerceAtLeast(1L),
        "voided" to voided,
        "productId" to productId?.take(128)?.takeIf { it.isNotBlank() },
        "productName" to productName?.take(120)?.takeIf { it.isNotBlank() },
        "partyId" to partyId?.take(128)?.takeIf { it.isNotBlank() },
        "partyName" to partyName?.take(120)?.takeIf { it.isNotBlank() },
        "category" to category?.take(80)?.takeIf { it.isNotBlank() },
        "note" to note?.take(400)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val transactionId: String = "",
    val action: String = AuditAction.CREATE.name,
    val summary: String = "",
    val previousAmount: Double = 0.0,
    val newAmount: Double = 0.0,
    val createdAt: Timestamp? = null
) {
    val actionEnum: AuditAction get() = AuditAction.safeParse(action)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessId" to businessId,
        "transactionId" to transactionId.take(128),
        "action" to actionEnum.name,
        "summary" to summary.ifBlank { "Transaction logged" }.take(400),
        "previousAmount" to previousAmount.coerceAtLeast(0.0),
        "newAmount" to newAmount.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp()
    )
}
