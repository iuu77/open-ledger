package com.ledgerai.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ledgerai.core.model.TransactionType
import kotlinx.coroutines.flow.Flow

data class TransactionSummaryTuple(
    val expenseCents: Long,
    val incomeCents: Long,
)

data class CategorySummaryTuple(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val amountCents: Long,
)

data class DailySummaryTuple(
    val dayStartMillis: Long,
    val expenseCents: Long,
    val incomeCents: Long,
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM categories ORDER BY type, priority DESC, sortOrder")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY priority DESC, sortOrder")
    fun observeCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type, priority DESC, sortOrder")
    suspend fun categoriesOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("UPDATE transactions SET categoryId = :newCategoryId, categoryName = :newCategoryName, categoryIcon = :newCategoryIcon, categoryColor = :newCategoryColor, updatedAtMillis = :updatedAtMillis WHERE categoryId = :oldCategoryId")
    suspend fun reassignTransactionsCategory(
        oldCategoryId: Long,
        newCategoryId: Long,
        newCategoryName: String,
        newCategoryIcon: String,
        newCategoryColor: Long,
        updatedAtMillis: Long,
    )

    @Query("UPDATE transactions SET categoryName = :categoryName, categoryIcon = :categoryIcon, categoryColor = :categoryColor, updatedAtMillis = :updatedAtMillis WHERE categoryId = :categoryId")
    suspend fun updateTransactionsCategorySnapshot(
        categoryId: Long,
        categoryName: String,
        categoryIcon: String,
        categoryColor: Long,
        updatedAtMillis: Long,
    )

    @Query("SELECT * FROM transactions WHERE amountCents > 0 ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC")
    suspend fun transactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC LIMIT :limit")
    suspend fun recentTransactions(limit: Int): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis >= :startMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC LIMIT :limit")
    suspend fun recentTransactionsSince(startMillis: Long, limit: Int): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis >= :startMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC")
    fun observeTransactionsSince(startMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis >= :startMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC LIMIT :limit")
    fun observeRecentTransactionsSince(startMillis: Long, limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun transactionCount(): Int

    @Query("SELECT COUNT(*) || ':' || COALESCE(MAX(updatedAtMillis), 0) FROM transactions WHERE amountCents > 0")
    fun observeTransactionChangeSignature(): Flow<String>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC")
    fun observeTransactionsBetween(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC LIMIT :limit")
    fun observeRecentTransactionsBetween(startMillis: Long, endMillis: Long, limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis ORDER BY isPinned DESC, occurredAtMillis DESC, id DESC")
    suspend fun transactionsBetween(startMillis: Long, endMillis: Long): List<TransactionEntity>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END), 0) AS expenseCents,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END), 0) AS incomeCents
        FROM transactions
        WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis
        """,
    )
    fun observeTransactionSummaryBetween(startMillis: Long, endMillis: Long): Flow<TransactionSummaryTuple>

    @Query("SELECT COUNT(*) FROM transactions WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis")
    fun observeTransactionCountBetween(startMillis: Long, endMillis: Long): Flow<Int>

    @Query(
        """
        SELECT
            categoryId,
            categoryName,
            categoryIcon,
            categoryColor,
            COALESCE(SUM(amountCents), 0) AS amountCents
        FROM transactions
        WHERE amountCents > 0
            AND type = :type
            AND occurredAtMillis BETWEEN :startMillis AND :endMillis
        GROUP BY categoryId, categoryName, categoryIcon, categoryColor
        ORDER BY amountCents DESC
        """,
    )
    fun observeCategorySummaryBetween(
        startMillis: Long,
        endMillis: Long,
        type: TransactionType,
    ): Flow<List<CategorySummaryTuple>>

    @Query(
        """
        SELECT
            ((occurredAtMillis + :timezoneOffsetMillis) / 86400000) * 86400000 - :timezoneOffsetMillis AS dayStartMillis,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END), 0) AS expenseCents,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END), 0) AS incomeCents
        FROM transactions
        WHERE amountCents > 0 AND occurredAtMillis BETWEEN :startMillis AND :endMillis
        GROUP BY dayStartMillis
        ORDER BY dayStartMillis ASC
        """,
    )
    fun observeDailySummaryBetween(
        startMillis: Long,
        endMillis: Long,
        timezoneOffsetMillis: Long,
    ): Flow<List<DailySummaryTuple>>

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransactions(transactions: List<TransactionEntity>)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Transaction
    suspend fun replaceTransactions(transactions: List<TransactionEntity>) {
        clearTransactions()
        insertTransactions(transactions)
    }

    @Transaction
    suspend fun replaceCategories(categories: List<CategoryEntity>) {
        clearCategories()
        insertCategories(categories)
    }

    @Query("SELECT * FROM chat_messages ORDER BY createdAtMillis ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAtMillis ASC, id ASC")
    suspend fun chatMessagesOnce(): List<ChatMessageEntity>

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun chatMessageCount(): Int

    @Query("SELECT COUNT(*) || ':' || COALESCE(MAX(createdAtMillis), 0) FROM chat_messages")
    fun observeChatMessageChangeSignature(): Flow<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessage(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessages(messages: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteChatMessageById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()

    @Transaction
    suspend fun replaceChatMessages(messages: List<ChatMessageEntity>) {
        clearChatMessages()
        upsertChatMessages(messages)
    }

    @Transaction
    suspend fun replaceLedgerData(
        replaceCategories: Boolean,
        categories: List<CategoryEntity>,
        replaceTransactions: Boolean,
        transactions: List<TransactionEntity>,
        replaceChat: Boolean,
        messages: List<ChatMessageEntity>,
    ) {
        if (replaceCategories) {
            clearCategories()
            insertCategories(categories)
        }
        if (replaceTransactions) {
            clearTransactions()
            insertTransactions(transactions)
        }
        if (replaceChat) {
            clearChatMessages()
            upsertChatMessages(messages)
        }
    }
}
