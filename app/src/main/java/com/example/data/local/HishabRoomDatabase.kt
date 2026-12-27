package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.AccountingTransaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_transactions")
data class CachedTransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val businessId: String,
    val clientTxId: String,
    val txType: String,
    val amount: Double,
    val cogsAmount: Double,
    val quantity: Double,
    val unitPrice: Double,
    val paidAmount: Double,
    val dueAmount: Double,
    val paymentMethod: String,
    val txDateMillis: Long,
    val voided: Boolean,
    val productId: String?,
    val productName: String?,
    val partyId: String?,
    val partyName: String?,
    val category: String?,
    val note: String?,
    val remoteUpdatedAtMillis: Long,
    val pendingSync: Boolean,
    val hasConflict: Boolean
) {
    fun toDomain(): AccountingTransaction = AccountingTransaction(
        id = id,
        userId = userId,
        businessId = businessId,
        clientTxId = clientTxId,
        txType = txType,
        amount = amount,
        cogsAmount = cogsAmount,
        quantity = quantity,
        unitPrice = unitPrice,
        paidAmount = paidAmount,
        dueAmount = dueAmount,
        paymentMethod = paymentMethod,
        txDateMillis = txDateMillis,
        voided = voided,
        productId = productId,
        productName = productName,
        partyId = partyId,
        partyName = partyName,
        category = category,
        note = note,
        pendingSync = pendingSync,
        hasConflict = hasConflict
    )
}

@Entity(tableName = "pending_mutations")
data class PendingMutationEntity(
    @PrimaryKey val mutationId: String,
    val userId: String,
    val businessId: String,
    val entityType: String, // "TRANSACTION", "PRODUCT", "PARTY"
    val action: String,     // "UPSERT", "DELETE"
    val targetDocId: String,
    val baseUpdatedAtMillis: Long,
    val payloadJson: String,
    val createdAtMillis: Long,
    val hasConflict: Boolean = false,
    val errorMessage: String? = null
)

@Dao
interface CachedTransactionDao {
    @Query("SELECT * FROM cached_transactions WHERE userId = :userId AND businessId = :businessId ORDER BY txDateMillis DESC")
    fun observeTransactions(userId: String, businessId: String): Flow<List<CachedTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CachedTransactionEntity)

    @Query("DELETE FROM cached_transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cached_transactions WHERE userId = :userId AND businessId = :businessId AND pendingSync = 0")
    suspend fun clearSyncedForBusiness(userId: String, businessId: String)
}

@Dao
interface PendingMutationDao {
    @Query("SELECT * FROM pending_mutations WHERE userId = :userId ORDER BY createdAtMillis ASC")
    fun observeForUser(userId: String): Flow<List<PendingMutationEntity>>

    @Query("SELECT * FROM pending_mutations WHERE userId = :userId ORDER BY createdAtMillis ASC")
    suspend fun getAllForUser(userId: String): List<PendingMutationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: PendingMutationEntity)

    @Query("DELETE FROM pending_mutations WHERE mutationId = :mutationId")
    suspend fun deleteById(mutationId: String)

    @Query("UPDATE pending_mutations SET hasConflict = 1, errorMessage = :error WHERE mutationId = :mutationId")
    suspend fun markConflict(mutationId: String, error: String)
}

@Database(
    entities = [CachedTransactionEntity::class, PendingMutationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class HishabDatabase : RoomDatabase() {
    abstract fun cachedTransactionDao(): CachedTransactionDao
    abstract fun pendingMutationDao(): PendingMutationDao

    companion object {
        @Volatile
        private var INSTANCE: HishabDatabase? = null

        fun getInstance(context: Context): HishabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HishabDatabase::class.java,
                    "hishab_offline_cache.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
