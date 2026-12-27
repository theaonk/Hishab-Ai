package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.NetworkMonitor
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedTransactionEntity
import com.example.data.local.HishabDatabase
import com.example.data.local.PendingMutationEntity
import com.example.domain.AccountingTransaction
import com.example.domain.AuditAction
import com.example.domain.AuditLog
import com.example.domain.BusinessProfile
import com.example.domain.Party
import com.example.domain.PartyType
import com.example.domain.Product
import com.example.domain.TransactionType
import com.example.domain.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.UUID

private const val TAG = "HishabRepository"

class HishabRepository(
    private val db: FirebaseFirestore,
    private val localDb: HishabDatabase,
    private val networkMonitor: NetworkMonitor,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = HishabDatabase.getInstance(context.applicationContext),
        networkMonitor = NetworkMonitor(context.applicationContext)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun businessesCol(uid: String) = userDoc(uid).collection("businesses")
    private fun businessDoc(uid: String, businessId: String) = businessesCol(uid).document(businessId)
    private fun productsCol(uid: String, businessId: String) = businessDoc(uid, businessId).collection("products")
    private fun partiesCol(uid: String, businessId: String) = businessDoc(uid, businessId).collection("parties")
    private fun transactionsCol(uid: String, businessId: String) = businessDoc(uid, businessId).collection("transactions")
    private fun auditLogsCol(uid: String, businessId: String) = businessDoc(uid, businessId).collection("auditLogs")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapAndHandleError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeBusinesses(userId: String): Flow<List<BusinessProfile>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/businesses"
        emitAll(
            businessesCol(userId).snapshots()
                .map { snap -> snap.toObjects(BusinessProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapAndHandleError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeProducts(userId: String, businessId: String): Flow<List<Product>> = flow {
        require(userId.isNotBlank() && businessId.isNotBlank())
        val path = "users/$userId/businesses/$businessId/products"
        emitAll(
            productsCol(userId, businessId).snapshots()
                .map { snap -> snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapAndHandleError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeParties(userId: String, businessId: String): Flow<List<Party>> = flow {
        require(userId.isNotBlank() && businessId.isNotBlank())
        val path = "users/$userId/businesses/$businessId/parties"
        emitAll(
            partiesCol(userId, businessId).snapshots()
                .map { snap -> snap.toObjects(Party::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapAndHandleError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeTransactions(userId: String, businessId: String): Flow<List<AccountingTransaction>> = flow {
        require(userId.isNotBlank() && businessId.isNotBlank())
        val path = "users/$userId/businesses/$businessId/transactions"
        emitAll(
            transactionsCol(userId, businessId)
                .orderBy("txDateMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    val items = snap.toObjects(
                        AccountingTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    // Update local offline Room cache quietly
                    cacheTransactionsLocally(userId, businessId, items)
                    items
                }
                .catch { error -> unwrapAndHandleError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeCachedTransactions(userId: String, businessId: String): Flow<List<AccountingTransaction>> =
        localDb.cachedTransactionDao().observeTransactions(userId, businessId)
            .map { list -> list.map { it.toDomain() } }

    fun observePendingMutations(userId: String): Flow<List<PendingMutationEntity>> =
        localDb.pendingMutationDao().observeForUser(userId)

    fun observeAuditLogs(userId: String, businessId: String): Flow<List<AuditLog>> = flow {
        require(userId.isNotBlank() && businessId.isNotBlank())
        val path = "users/$userId/businesses/$businessId/auditLogs"
        emitAll(
            auditLogsCol(userId, businessId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapAndHandleError(error, OperationType.LIST, path, userId) }
        )
    }

    private suspend fun cacheTransactionsLocally(
        userId: String,
        businessId: String,
        items: List<AccountingTransaction>
    ) {
        try {
            val entities = items.map { tx ->
                CachedTransactionEntity(
                    id = tx.id,
                    userId = userId,
                    businessId = businessId,
                    clientTxId = tx.clientTxId,
                    txType = tx.txType,
                    amount = tx.amount,
                    cogsAmount = tx.cogsAmount,
                    quantity = tx.quantity,
                    unitPrice = tx.unitPrice,
                    paidAmount = tx.paidAmount,
                    dueAmount = tx.dueAmount,
                    paymentMethod = tx.paymentMethod,
                    txDateMillis = tx.txDateMillis,
                    voided = tx.voided,
                    productId = tx.productId,
                    productName = tx.productName,
                    partyId = tx.partyId,
                    partyName = tx.partyName,
                    category = tx.category,
                    note = tx.note,
                    remoteUpdatedAtMillis = tx.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    pendingSync = false,
                    hasConflict = false
                )
            }
            localDb.cachedTransactionDao().clearSyncedForBusiness(userId, businessId)
            localDb.cachedTransactionDao().upsertAll(entities)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update local Room cache: ${e.message}")
        }
    }

    private fun unwrapAndHandleError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun createInitialProfileAndBusiness(
        name: String,
        phoneNumber: String?,
        email: String?,
        businessName: String,
        category: String,
        address: String?,
        openingCash: Double,
        preferredLanguage: String
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val bizRef = businessesCol(uid).document()
            val bizId = bizRef.id
            path = "users/$uid"

            val userProfile = UserProfile(
                userId = uid,
                name = name.ifBlank { "ব্যবসায়ী" }.take(100),
                phoneNumber = phoneNumber?.takeIf { it.isNotBlank() },
                email = email?.takeIf { it.isNotBlank() },
                preferredLanguage = if (preferredLanguage == "en") "en" else "bn",
                activeBusinessId = bizId
            )

            val businessProfile = BusinessProfile(
                userId = uid,
                businessName = businessName.ifBlank { "আমার ব্যবসা" }.take(120),
                category = category.ifBlank { "General Store" }.take(80),
                address = address?.takeIf { it.isNotBlank() },
                phoneNumber = phoneNumber?.takeIf { it.isNotBlank() },
                preferredLanguage = if (preferredLanguage == "en") "en" else "bn",
                openingCash = openingCash.coerceAtLeast(0.0)
            )

            val batch = db.batch()
            batch.set(userDoc(uid), userProfile.toCreateMap())
            batch.set(bizRef, businessProfile.toCreateMap())
            batch.commit().await()

            Result.success(bizId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createBusiness(
        businessName: String,
        category: String,
        address: String?,
        phoneNumber: String?,
        openingCash: Double,
        preferredLanguage: String
    ): Result<String> {
        var path = "users/businesses"
        return try {
            val uid = requireUserId()
            val bizRef = businessesCol(uid).document()
            path = bizRef.path
            val business = BusinessProfile(
                userId = uid,
                businessName = businessName.trim().take(120),
                category = category.trim().ifBlank { "General" }.take(80),
                address = address?.trim()?.takeIf { it.isNotBlank() },
                phoneNumber = phoneNumber?.trim()?.takeIf { it.isNotBlank() },
                preferredLanguage = if (preferredLanguage == "en") "en" else "bn",
                openingCash = openingCash.coerceAtLeast(0.0)
            )
            val batch = db.batch()
            batch.set(bizRef, business.toCreateMap())
            batch.update(
                userDoc(uid),
                mapOf(
                    "activeBusinessId" to bizRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(bizRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserLanguageAndActiveBusiness(
        preferredLanguage: String? = null,
        activeBusinessId: String? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (preferredLanguage != null) {
                updates["preferredLanguage"] = if (preferredLanguage == "en") "en" else "bn"
            }
            if (activeBusinessId != null) {
                updates["activeBusinessId"] = activeBusinessId.take(128)
            }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProduct(businessId: String, product: Product): Result<String> {
        var path = "products"
        return try {
            val uid = requireUserId()
            require(businessId.isNotBlank()) { "Business ID required" }
            val col = productsCol(uid, businessId)
            val isNew = product.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(product.id)
            path = docRef.path

            val normalized = product.copy(userId = uid, businessId = businessId)
            if (isNew) {
                docRef.set(normalized.toCreateMap()).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "nameBn" to normalized.nameBn.take(120),
                    "unit" to normalized.unit.ifBlank { "পিস" }.take(30),
                    "purchasePrice" to normalized.purchasePrice.coerceAtLeast(0.0),
                    "sellingPrice" to normalized.sellingPrice.coerceAtLeast(0.0),
                    "stockQuantity" to normalized.stockQuantity.coerceAtLeast(0.0),
                    "lowStockThreshold" to normalized.lowStockThreshold.coerceAtLeast(0.0),
                    "openingStock" to normalized.openingStock.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                normalized.nameEn?.takeIf { it.isNotBlank() }?.let { updates["nameEn"] = it.take(120) }
                normalized.sku?.takeIf { it.isNotBlank() }?.let { updates["sku"] = it.take(60) }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(businessId: String, productId: String): Result<Unit> {
        var path = "products"
        return try {
            val uid = requireUserId()
            val docRef = productsCol(uid, businessId).document(productId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertParty(businessId: String, party: Party): Result<String> {
        var path = "parties"
        return try {
            val uid = requireUserId()
            require(businessId.isNotBlank()) { "Business ID required" }
            val col = partiesCol(uid, businessId)
            val isNew = party.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(party.id)
            path = docRef.path

            val normalized = party.copy(userId = uid, businessId = businessId)
            if (isNew) {
                docRef.set(normalized.toCreateMap()).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to normalized.name.take(120),
                    "partyType" to normalized.typeEnum.name,
                    "balanceDue" to normalized.balanceDue.coerceAtLeast(0.0),
                    "totalVolume" to normalized.totalVolume.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                normalized.phone?.takeIf { it.isNotBlank() }?.let { updates["phone"] = it.take(30) }
                normalized.notes?.takeIf { it.isNotBlank() }?.let { updates["notes"] = it.take(300) }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a transaction atomically with stock adjustment, party balance update, and audit log.
     * If offline, stores in Room local cache & pending mutation outbox so data is never silently lost.
     */
    suspend fun recordTransactionAtomic(
        businessId: String,
        transaction: AccountingTransaction,
        matchedProduct: Product? = null,
        matchedParty: Party? = null
    ): Result<String> {
        var path = "transactions"
        return try {
            val uid = requireUserId()
            require(businessId.isNotBlank()) { "Business ID required" }
            require(transaction.amount > 0.0) { "Amount must be greater than zero" }

            val txCol = transactionsCol(uid, businessId)
            val txDoc = txCol.document()
            val txId = txDoc.id
            path = txDoc.path
            val clientTxId = transaction.clientTxId.ifBlank { UUID.randomUUID().toString() }

            // Compute COGS deterministically if product matched on SALE
            val qty = transaction.quantity.coerceAtLeast(0.0)
            val computedCogs = if (transaction.typeEnum == TransactionType.SALE && matchedProduct != null) {
                val unitQty = if (qty > 0.0) qty else if (matchedProduct.sellingPrice > 0) transaction.amount / matchedProduct.sellingPrice else 1.0
                (unitQty * matchedProduct.purchasePrice).coerceAtLeast(0.0)
            } else {
                transaction.cogsAmount.coerceAtLeast(0.0)
            }

            val finalTx = transaction.copy(
                id = txId,
                userId = uid,
                businessId = businessId,
                clientTxId = clientTxId,
                cogsAmount = computedCogs,
                productId = matchedProduct?.id ?: transaction.productId,
                productName = matchedProduct?.nameBn ?: transaction.productName,
                partyId = matchedParty?.id ?: transaction.partyId,
                partyName = matchedParty?.name ?: transaction.partyName
            )

            // If offline, enqueue in Room immediately so nothing is lost
            if (!networkMonitor.isCurrentlyOnline()) {
                enqueueOfflineTransaction(uid, businessId, finalTx)
                return Result.success(txId)
            }

            val batch = db.batch()
            batch.set(txDoc, finalTx.toCreateMap())

            // Update inventory stock automatically on SALE or PURCHASE
            if (matchedProduct != null && matchedProduct.id.isNotBlank()) {
                val prodRef = productsCol(uid, businessId).document(matchedProduct.id)
                val effectiveQty = if (qty > 0.0) qty else 1.0
                val newStock = when (finalTx.typeEnum) {
                    TransactionType.SALE -> (matchedProduct.stockQuantity - effectiveQty).coerceAtLeast(0.0)
                    TransactionType.PURCHASE -> matchedProduct.stockQuantity + effectiveQty
                    else -> matchedProduct.stockQuantity
                }
                batch.update(
                    prodRef,
                    mapOf(
                        "stockQuantity" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Update or create party due balance automatically
            if (matchedParty != null && matchedParty.id.isNotBlank()) {
                val partyRef = partiesCol(uid, businessId).document(matchedParty.id)
                val newDue = when (finalTx.typeEnum) {
                    TransactionType.SALE, TransactionType.INCOME ->
                        (matchedParty.balanceDue + finalTx.dueAmount).coerceAtLeast(0.0)
                    TransactionType.CUSTOMER_PAYMENT ->
                        (matchedParty.balanceDue - finalTx.amount).coerceAtLeast(0.0)
                    TransactionType.PURCHASE, TransactionType.EXPENSE ->
                        (matchedParty.balanceDue + finalTx.dueAmount).coerceAtLeast(0.0)
                    TransactionType.SUPPLIER_PAYMENT ->
                        (matchedParty.balanceDue - finalTx.amount).coerceAtLeast(0.0)
                    else -> matchedParty.balanceDue
                }
                batch.update(
                    partyRef,
                    mapOf(
                        "balanceDue" to newDue,
                        "totalVolume" to (matchedParty.totalVolume + finalTx.amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (!finalTx.partyName.isNullOrBlank() &&
                (finalTx.dueAmount > 0.0 ||
                    finalTx.typeEnum == TransactionType.CUSTOMER_PAYMENT ||
                    finalTx.typeEnum == TransactionType.SUPPLIER_PAYMENT)
            ) {
                val partyType = when (finalTx.typeEnum) {
                    TransactionType.PURCHASE, TransactionType.EXPENSE, TransactionType.SUPPLIER_PAYMENT -> PartyType.SUPPLIER
                    else -> PartyType.CUSTOMER
                }
                val newPartyRef = partiesCol(uid, businessId).document()
                val newParty = Party(
                    userId = uid,
                    businessId = businessId,
                    name = finalTx.partyName.take(120),
                    partyType = partyType.name,
                    balanceDue = finalTx.dueAmount.coerceAtLeast(0.0),
                    totalVolume = finalTx.amount
                )
                batch.set(newPartyRef, newParty.toCreateMap())
            }

            // Append immutable AuditLog
            val auditRef = auditLogsCol(uid, businessId).document()
            val audit = AuditLog(
                userId = uid,
                businessId = businessId,
                transactionId = txId,
                action = AuditAction.CREATE.name,
                summary = "${finalTx.typeEnum.labelBn}: ${finalTx.productName ?: finalTx.category ?: finalTx.note ?: ""} (${finalTx.amount} ৳)".take(400),
                previousAmount = 0.0,
                newAmount = finalTx.amount
            )
            batch.set(auditRef, audit.toCreateMap())

            batch.commit().await()
            Result.success(txId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransactionWithAudit(
        businessId: String,
        original: AccountingTransaction,
        updated: AccountingTransaction
    ): Result<Unit> {
        var path = "transactions"
        return try {
            val uid = requireUserId()
            require(original.id.isNotBlank())
            val txRef = transactionsCol(uid, businessId).document(original.id)
            path = txRef.path

            val updates = mutableMapOf<String, Any>(
                "txType" to updated.typeEnum.name,
                "amount" to updated.amount.coerceAtLeast(0.01),
                "cogsAmount" to updated.cogsAmount.coerceAtLeast(0.0),
                "quantity" to updated.quantity.coerceAtLeast(0.0),
                "unitPrice" to updated.unitPrice.coerceAtLeast(0.0),
                "paidAmount" to updated.paidAmount.coerceAtLeast(0.0),
                "dueAmount" to updated.dueAmount.coerceAtLeast(0.0),
                "paymentMethod" to updated.paymentEnum.name,
                "txDateMillis" to updated.txDateMillis.coerceAtLeast(1L),
                "voided" to updated.voided,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updated.productId?.takeIf { it.isNotBlank() }?.let { updates["productId"] = it.take(128) }
            updated.productName?.takeIf { it.isNotBlank() }?.let { updates["productName"] = it.take(120) }
            updated.partyId?.takeIf { it.isNotBlank() }?.let { updates["partyId"] = it.take(128) }
            updated.partyName?.takeIf { it.isNotBlank() }?.let { updates["partyName"] = it.take(120) }
            updated.category?.takeIf { it.isNotBlank() }?.let { updates["category"] = it.take(80) }
            updated.note?.takeIf { it.isNotBlank() }?.let { updates["note"] = it.take(400) }

            val auditRef = auditLogsCol(uid, businessId).document()
            val audit = AuditLog(
                userId = uid,
                businessId = businessId,
                transactionId = original.id,
                action = AuditAction.UPDATE.name,
                summary = "সংশোধন: ${original.typeEnum.labelBn} ${original.amount} -> ${updated.amount} ৳".take(400),
                previousAmount = original.amount,
                newAmount = updated.amount
            )

            val batch = db.batch()
            batch.update(txRef, updates)
            batch.set(auditRef, audit.toCreateMap())
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionWithAudit(
        businessId: String,
        tx: AccountingTransaction
    ): Result<Unit> {
        var path = "transactions"
        return try {
            val uid = requireUserId()
            val txRef = transactionsCol(uid, businessId).document(tx.id)
            path = txRef.path

            val auditRef = auditLogsCol(uid, businessId).document()
            val audit = AuditLog(
                userId = uid,
                businessId = businessId,
                transactionId = tx.id,
                action = AuditAction.DELETE.name,
                summary = "মুছে ফেলা হয়েছে: ${tx.typeEnum.labelBn} ${tx.amount} ৳ (${tx.note ?: ""})".take(400),
                previousAmount = tx.amount,
                newAmount = 0.0
            )

            val batch = db.batch()
            batch.delete(txRef)
            batch.set(auditRef, audit.toCreateMap())
            batch.commit().await()
            localDb.cachedTransactionDao().deleteById(tx.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun enqueueOfflineTransaction(
        uid: String,
        businessId: String,
        tx: AccountingTransaction
    ) {
        localDb.cachedTransactionDao().upsert(
            CachedTransactionEntity(
                id = tx.id,
                userId = uid,
                businessId = businessId,
                clientTxId = tx.clientTxId,
                txType = tx.txType,
                amount = tx.amount,
                cogsAmount = tx.cogsAmount,
                quantity = tx.quantity,
                unitPrice = tx.unitPrice,
                paidAmount = tx.paidAmount,
                dueAmount = tx.dueAmount,
                paymentMethod = tx.paymentMethod,
                txDateMillis = tx.txDateMillis,
                voided = tx.voided,
                productId = tx.productId,
                productName = tx.productName,
                partyId = tx.partyId,
                partyName = tx.partyName,
                category = tx.category,
                note = tx.note,
                remoteUpdatedAtMillis = System.currentTimeMillis(),
                pendingSync = true,
                hasConflict = false
            )
        )

        val json = JSONObject().apply {
            put("clientTxId", tx.clientTxId)
            put("txType", tx.txType)
            put("amount", tx.amount)
            put("cogsAmount", tx.cogsAmount)
            put("quantity", tx.quantity)
            put("unitPrice", tx.unitPrice)
            put("paidAmount", tx.paidAmount)
            put("dueAmount", tx.dueAmount)
            put("paymentMethod", tx.paymentMethod)
            put("txDateMillis", tx.txDateMillis)
            put("voided", tx.voided)
            tx.productId?.let { put("productId", it) }
            tx.productName?.let { put("productName", it) }
            tx.partyId?.let { put("partyId", it) }
            tx.partyName?.let { put("partyName", it) }
            tx.category?.let { put("category", it) }
            tx.note?.let { put("note", it) }
        }

        localDb.pendingMutationDao().enqueue(
            PendingMutationEntity(
                mutationId = UUID.randomUUID().toString(),
                userId = uid,
                businessId = businessId,
                entityType = "TRANSACTION",
                action = "UPSERT",
                targetDocId = tx.id,
                baseUpdatedAtMillis = 0L,
                payloadJson = json.toString(),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Flushes offline pending Room mutations to Firestore when connectivity returns,
     * checking for remote timestamp conflicts before overwriting existing documents.
     */
    suspend fun syncPendingMutations(userId: String): Result<Int> {
        if (!networkMonitor.isCurrentlyOnline()) return Result.success(0)
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val pending = localDb.pendingMutationDao().getAllForUser(uid)
            var syncedCount = 0

            for (item in pending) {
                if (item.hasConflict) continue
                try {
                    if (item.entityType == "TRANSACTION" && item.action == "UPSERT") {
                        val json = JSONObject(item.payloadJson)
                        val docRef = transactionsCol(uid, item.businessId).document(item.targetDocId)
                        val existingSnap = docRef.get().await()
                        if (existingSnap.exists() && item.baseUpdatedAtMillis > 0L) {
                            val remoteUpdated = existingSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                            if (remoteUpdated > item.baseUpdatedAtMillis) {
                                localDb.pendingMutationDao().markConflict(
                                    item.mutationId,
                                    "Remote record was modified newer than offline edit"
                                )
                                continue
                            }
                        }
                        val tx = AccountingTransaction(
                            id = item.targetDocId,
                            userId = uid,
                            businessId = item.businessId,
                            clientTxId = json.getString("clientTxId"),
                            txType = json.getString("txType"),
                            amount = json.getDouble("amount"),
                            cogsAmount = json.optDouble("cogsAmount", 0.0),
                            quantity = json.optDouble("quantity", 0.0),
                            unitPrice = json.optDouble("unitPrice", 0.0),
                            paidAmount = json.optDouble("paidAmount", 0.0),
                            dueAmount = json.optDouble("dueAmount", 0.0),
                            paymentMethod = json.optString("paymentMethod", "CASH"),
                            txDateMillis = json.optLong("txDateMillis", System.currentTimeMillis()),
                            voided = json.optBoolean("voided", false),
                            productId = json.optString("productId").takeIf { it.isNotBlank() },
                            productName = json.optString("productName").takeIf { it.isNotBlank() },
                            partyId = json.optString("partyId").takeIf { it.isNotBlank() },
                            partyName = json.optString("partyName").takeIf { it.isNotBlank() },
                            category = json.optString("category").takeIf { it.isNotBlank() },
                            note = json.optString("note").takeIf { it.isNotBlank() }
                        )
                        val auditRef = auditLogsCol(uid, item.businessId).document()
                        val audit = AuditLog(
                            userId = uid,
                            businessId = item.businessId,
                            transactionId = tx.id,
                            action = AuditAction.CREATE.name,
                            summary = "অফলাইন সিঙ্ক: ${tx.typeEnum.labelBn} ${tx.amount} ৳".take(400),
                            previousAmount = 0.0,
                            newAmount = tx.amount
                        )
                        val batch = db.batch()
                        if (existingSnap.exists()) {
                            val updates = mutableMapOf<String, Any>(
                                "txType" to tx.typeEnum.name,
                                "amount" to tx.amount.coerceAtLeast(0.01),
                                "cogsAmount" to tx.cogsAmount.coerceAtLeast(0.0),
                                "quantity" to tx.quantity.coerceAtLeast(0.0),
                                "unitPrice" to tx.unitPrice.coerceAtLeast(0.0),
                                "paidAmount" to tx.paidAmount.coerceAtLeast(0.0),
                                "dueAmount" to tx.dueAmount.coerceAtLeast(0.0),
                                "paymentMethod" to tx.paymentEnum.name,
                                "txDateMillis" to tx.txDateMillis.coerceAtLeast(1L),
                                "voided" to tx.voided,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            tx.productId?.let { updates["productId"] = it.take(128) }
                            tx.productName?.let { updates["productName"] = it.take(120) }
                            tx.partyId?.let { updates["partyId"] = it.take(128) }
                            tx.partyName?.let { updates["partyName"] = it.take(120) }
                            tx.category?.let { updates["category"] = it.take(80) }
                            tx.note?.let { updates["note"] = it.take(400) }
                            batch.update(docRef, updates)
                        } else {
                            batch.set(docRef, tx.toCreateMap())
                        }
                        batch.set(auditRef, audit.toCreateMap())
                        batch.commit().await()
                        localDb.pendingMutationDao().deleteById(item.mutationId)
                        syncedCount++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "users/$uid/businesses/${item.businessId}")
                }
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveConflictKeepLocal(userId: String, mutationId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val all = localDb.pendingMutationDao().getAllForUser(uid)
            val item = all.firstOrNull { it.mutationId == mutationId }
                ?: return Result.failure(IllegalArgumentException("Mutation not found"))
            localDb.pendingMutationDao().enqueue(item.copy(baseUpdatedAtMillis = 0L, hasConflict = false, errorMessage = null))
            syncPendingMutations(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveConflictDiscardLocal(mutationId: String) {
        localDb.pendingMutationDao().deleteById(mutationId)
    }
}
